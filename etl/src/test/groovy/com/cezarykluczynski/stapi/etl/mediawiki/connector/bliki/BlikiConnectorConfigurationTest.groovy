package com.cezarykluczynski.stapi.etl.mediawiki.connector.bliki

import com.cezarykluczynski.stapi.etl.mediawiki.configuration.MediaWikiSourceProperties
import com.cezarykluczynski.stapi.etl.mediawiki.configuration.MediaWikiSourcesProperties
import com.cezarykluczynski.stapi.etl.mediawiki.util.constant.ConnectionConstant
import com.cezarykluczynski.stapi.etl.mediawiki.util.constant.UserAgent
import com.sun.net.httpserver.HttpServer
import org.springframework.http.client.SimpleClientHttpRequestFactory
import org.springframework.web.client.RestTemplate
import spock.lang.Specification

class BlikiConnectorConfigurationTest extends Specification {

	private static final String MEMORY_ALPHA_EN_API_URL = 'MEMORY_ALPHA_EN_API_URL'
	private static final String MEMORY_BETA_EN_API_URL = 'MEMORY_BETA_EN_API_URL'
	private static final String TECHNICAL_HELPER_API_URL = 'TECHNICAL_HELPER_API_URL'

	private MediaWikiSourcesProperties mediaWikiSourcesProperties

	private BlikiConnectorConfiguration blikiConnectorConfiguration

	void setup() {
		mediaWikiSourcesProperties = new MediaWikiSourcesProperties()

		mediaWikiSourcesProperties.memoryAlphaEn = new MediaWikiSourceProperties()
		mediaWikiSourcesProperties.memoryAlphaEn.apiUrl = MEMORY_ALPHA_EN_API_URL
		mediaWikiSourcesProperties.memoryBetaEn = new MediaWikiSourceProperties()
		mediaWikiSourcesProperties.memoryBetaEn.apiUrl = MEMORY_BETA_EN_API_URL
		mediaWikiSourcesProperties.technicalHelper = new MediaWikiSourceProperties()
		mediaWikiSourcesProperties.technicalHelper.apiUrl = TECHNICAL_HELPER_API_URL
		blikiConnectorConfiguration = new BlikiConnectorConfiguration(
				mediaWikiSourcesProperties: mediaWikiSourcesProperties
		)
	}

	void "creates Memory Alpha EN user decorator"() {
		when:
		UserDecorator userDecorator = blikiConnectorConfiguration.memoryAlphaEnUserDecorator()

		then:
		userDecorator.actionUrl == MEMORY_ALPHA_EN_API_URL
	}

	void "creates Memory Beta EN user decorator"() {
		when:
		UserDecorator userDecorator = blikiConnectorConfiguration.memoryBetaEnUserDecorator()

		then:
		userDecorator.actionUrl == MEMORY_BETA_EN_API_URL
	}

	void "creates technical helper user decorator"() {
		when:
		UserDecorator userDecorator = blikiConnectorConfiguration.technicalHelperUserDecorator()

		then:
		userDecorator.actionUrl == TECHNICAL_HELPER_API_URL
	}

	void "creates RestTemplate"() {
		when:
		RestTemplate restTemplate = blikiConnectorConfiguration.restTemplate()

		then:
		restTemplate.requestFactory instanceof SimpleClientHttpRequestFactory
		((SimpleClientHttpRequestFactory) restTemplate.requestFactory).connectTimeout == ConnectionConstant.CONNECTION_TIMEOUT
		((SimpleClientHttpRequestFactory) restTemplate.requestFactory).readTimeout == ConnectionConstant.SOCKET_TIMEOUT
	}

	void "RestTemplate sends STAPI user agent"() {
		given:
		List<String> userAgents = []
		HttpServer httpServer = HttpServer.create(new InetSocketAddress(InetAddress.loopbackAddress, 0), 0)
		httpServer.createContext('/') { exchange ->
			userAgents.add(exchange.requestHeaders.getFirst('User-Agent'))
			exchange.sendResponseHeaders(204, -1)
			exchange.close()
		}
		httpServer.start()
		RestTemplate restTemplate = blikiConnectorConfiguration.restTemplate()

		when:
		restTemplate.getForEntity("http://localhost:${httpServer.address.port}/", String)

		then:
		userAgents == [UserAgent.VALUE]

		cleanup:
		httpServer.stop(0)
	}

}
