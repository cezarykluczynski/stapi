package com.cezarykluczynski.stapi.etl.common.service.step.check.investigation

import com.cezarykluczynski.stapi.etl.common.service.step.check.snapshot.EntityType
import spock.lang.Specification
import tools.jackson.databind.json.JsonMapper

class StepCheckResourcesTest extends Specification {

	StepCheckResources stepCheckResources = new StepCheckResources(JsonMapper.builder().build())

	void "reads the system prompt"() {
		expect:
		stepCheckResources.systemPrompt.contains('UNEXPLAINED')
		!stepCheckResources.systemPrompt.contains('\r')
	}

	void "every tool is described, and requires only inputs that it has"() {
		expect:
		stepCheckResources.tools.size() == 10
		stepCheckResources.tools.valueStream().toList().each {
			assert it.path('name').asString() ==~ /[a-z_]+/
			assert it.path('description').asString().length() > 50
			assert it.path('input_schema').path('required').valueStream().allMatch { required ->
				it.path('input_schema').path('properties').has(required.asString()) }
		}
	}

	void "values that Claude can choose are the ones of the enums"() {
		given:
		Closure<List<String>> toNames = { Class type -> type.enumConstants*.name() }

		expect:
		choices('/1/input_schema/properties/entity_type') == toNames(EntityType)
		choices('/9/input_schema/properties/verdict') == toNames(InvestigationReport.Verdict)
		choices('/9/input_schema/properties/findings/items/properties/cause') == toNames(InvestigationReport.Cause)
		choices('/9/input_schema/properties/findings/items/properties/data') == toNames(InvestigationReport.Data)
	}

	private List<String> choices(String path) {
		stepCheckResources.tools.at(path + '/enum').valueStream()*.asString()
	}

}
