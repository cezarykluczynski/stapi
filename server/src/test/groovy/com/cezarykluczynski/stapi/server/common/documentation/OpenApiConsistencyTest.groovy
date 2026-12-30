package com.cezarykluczynski.stapi.server.common.documentation

import com.cezarykluczynski.stapi.model.external_link.entity.enums.ExternalLinkType
import com.cezarykluczynski.stapi.model.external_link.entity.enums.ExternalLinkTypeVariant
import jakarta.ws.rs.BeanParam
import jakarta.ws.rs.FormParam
import jakarta.ws.rs.GET
import jakarta.ws.rs.POST
import jakarta.ws.rs.Path
import jakarta.ws.rs.QueryParam
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider
import org.springframework.core.io.ClassPathResource
import org.springframework.core.type.filter.RegexPatternTypeFilter
import org.yaml.snakeyaml.Yaml
import spock.lang.Shared
import spock.lang.Specification

import java.lang.reflect.Field
import java.lang.reflect.Method
import java.time.LocalDate
import java.util.regex.Pattern

/**
 * Compares stapi.yaml, from which the clients are generated, with what the endpoints really accept and return.
 */
class OpenApiConsistencyTest extends Specification {

	private static final String BASE_PACKAGE = 'com.cezarykluczynski.stapi.server'
	private static final String FORM = 'form'
	private static final String QUERY = 'query'

	// except for data version, these are used only by the website
	private static final String WEBSITE_ENDPOINTS = 'GET /v1/rest/common/'

	// accepted by the server only for compatibility with older API users
	private static final Map<String, String> UNDOCUMENTED = [
			'POST /v1/rest/literature/search'     : 'name',
			'POST /v1/rest/spacecraftClass/search': 'warpCapable',
			'POST /v2/rest/spacecraftClass/search': 'warpCapable'
	]

	private static final Map<Class, String> TYPES = [
			(Boolean)  : 'boolean',
			(Integer)  : 'integer',
			(Float)    : 'number',
			(Double)   : 'number',
			(String)   : 'string',
			(LocalDate): 'string'
	]

	@Shared
	private Map<String, Map> documentedOperations

	@Shared
	private Map<String, Method> implementedOperations

	@Shared
	private Map externalLinkSchema

	void setupSpec() {
		Map openApi = new ClassPathResource('openapi/stapi.yaml').inputStream.withCloseable { new Yaml().load(it) } as Map
		externalLinkSchema = openApi.components.schemas.ExternalLink
		documentedOperations = [:]
		openApi.paths.each { path, operations ->
			operations.each { method, operation ->
				documentedOperations["${method.toUpperCase()} $path".toString()] = operation
			}
		}
		implementedOperations = findEndpointClasses().collectMany { endpointClass ->
			endpointClass.declaredMethods.findAll { it.isAnnotationPresent(GET) || it.isAnnotationPresent(POST) }
		}.collectEntries { [toOperationName(it), it] }
	}

	void "every endpoint is documented, and every documented endpoint exists"() {
		when:
		Set<String> undocumented = implementedOperations.keySet() - documentedOperations.keySet()

		then:
		documentedOperations.size() > 150
		documentedOperations.keySet() - implementedOperations.keySet() == [] as Set
		undocumented.findAll { !it.startsWith(WEBSITE_ENDPOINTS) } == [] as Set
	}

	void "documented parameters are the ones that endpoints read"() {
		when:
		Map<String, Map> differences = documentedOperations.keySet().collectEntries { name ->
			Map documented = getDocumentedParameters(documentedOperations[name])
			Map implemented = getImplementedParameters(implementedOperations[name])
			implemented.remove(UNDOCUMENTED[name])
			[name, [onlyDocumented: documented - implemented, onlyImplemented: implemented - documented]]
		}.findAll { name, difference -> difference.onlyDocumented || difference.onlyImplemented }

		then:
		differences == [:]
	}

	void "documented responses are the ones that endpoints return"() {
		when:
		Map<String, String> differences = documentedOperations.collectEntries { name, operation ->
			String documented = operation.responses[200].content['application/json'].schema['$ref'].split('/').last()
			String implemented = implementedOperations[name].returnType.simpleName - 'DTO'
			[name, documented == implemented ? null : "$documented is documented, $implemented is returned".toString()]
		}.findAll { name, difference -> difference != null }

		then:
		differences == [:]
	}

	void "documented types and variants of external links are the ones that exist"() {
		given:
		Map properties = externalLinkSchema.get('properties')

		expect:
		findValues(properties.type.description) == ExternalLinkType.values()*.name()
		findValues(properties.variant.description) == ExternalLinkTypeVariant.values()*.name()
	}

	void "every operation documents errors"() {
		expect:
		documentedOperations.findAll { name, operation -> !operation.responses.default }.keySet().empty
	}

	private static List<String> findValues(String description) {
		description.findAll(/\b[A-Z][A-Z_]+\b/)
	}

	private static List<Class> findEndpointClasses() {
		ClassPathScanningCandidateComponentProvider provider = new ClassPathScanningCandidateComponentProvider(false)
		provider.addIncludeFilter(new RegexPatternTypeFilter(Pattern.compile('.*RestEndpoint')))
		provider.findCandidateComponents(BASE_PACKAGE)
				.collect { OpenApiConsistencyTest.classLoader.loadClass(it.beanClassName) }
	}

	private static String toOperationName(Method method) {
		String httpMethod = method.isAnnotationPresent(GET) ? 'GET' : 'POST'
		String path = method.isAnnotationPresent(Path) ? "/${method.getAnnotation(Path).value()}" : ''
		"$httpMethod ${method.declaringClass.ADDRESS}$path"
	}

	private static Map<String, List<String>> getDocumentedParameters(Map operation) {
		Map<String, List<String>> parameters = (operation.parameters ?: []).collectEntries { [it.name, [it.in, it.schema.type]] }
		Map formSchema = operation.requestBody?.content?.get('application/x-www-form-urlencoded')?.schema
		parameters + (formSchema?.get('properties') ?: [:]).collectEntries { name, schema -> [name, [FORM, schema.type]] }
	}

	private static Map<String, List<String>> getImplementedParameters(Method method) {
		Map<String, List<String>> parameters = [:]
		method.parameters.each { parameter ->
			if (parameter.isAnnotationPresent(BeanParam)) {
				parameters.putAll(getBeanParameters(parameter.type))
			} else {
				parameters[parameter.getAnnotation(QueryParam).value()] = [QUERY, toDocumentedType(parameter.type)]
			}
		}
		parameters
	}

	private static Map<String, List<String>> getBeanParameters(Class beanClass) {
		Map<String, List<String>> parameters = [:]
		for (Class currentClass = beanClass; currentClass != Object; currentClass = currentClass.superclass) {
			currentClass.declaredFields.each { Field field ->
				if (field.isAnnotationPresent(FormParam)) {
					parameters[field.getAnnotation(FormParam).value()] = [FORM, toDocumentedType(field.type)]
				} else if (field.isAnnotationPresent(QueryParam)) {
					parameters[field.getAnnotation(QueryParam).value()] = [QUERY, toDocumentedType(field.type)]
				}
			}
		}
		parameters
	}

	private static String toDocumentedType(Class type) {
		type.enum ? 'string' : TYPES[type]
	}

}
