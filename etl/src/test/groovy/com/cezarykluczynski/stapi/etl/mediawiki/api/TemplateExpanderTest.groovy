package com.cezarykluczynski.stapi.etl.mediawiki.api

import com.cezarykluczynski.stapi.etl.mediawiki.api.enums.MediaWikiSource
import com.cezarykluczynski.stapi.etl.mediawiki.connector.bliki.BlikiConnector
import spock.lang.Specification

class TemplateExpanderTest extends Specification {

	private static final String TEMPLATE_CALL = '{{Const/nEpisodesTRR}}'
	private static final Map<String, String> PARAMS = [action: 'expandtemplates', text: TEMPLATE_CALL, prop: 'wikitext']

	private BlikiConnector blikiConnectorMock

	private TemplateExpander templateExpander

	void setup() {
		blikiConnectorMock = Mock()
		templateExpander = new TemplateExpander(blikiConnectorMock)
	}

	void "expands wikitext once per run and source"() {
		when:
		Optional<String> first = templateExpander.expand(TEMPLATE_CALL, MediaWikiSource.MEMORY_ALPHA_EN)
		Optional<String> second = templateExpander.expand(TEMPLATE_CALL, MediaWikiSource.MEMORY_ALPHA_EN)

		then:
		1 * blikiConnectorMock.readXML(PARAMS, MediaWikiSource.MEMORY_ALPHA_EN) >>
				'<?xml version="1.0"?><api><expandtemplates><wikitext xml:space="preserve"> 108 </wikitext></expandtemplates></api>'
		0 * _
		first.get() == '108'
		second.get() == '108'
	}

	void "returns empty optional when response has no expanded wikitext"() {
		when:
		Optional<String> result = templateExpander.expand(TEMPLATE_CALL, MediaWikiSource.MEMORY_ALPHA_EN)

		then:
		1 * blikiConnectorMock.readXML(PARAMS, MediaWikiSource.MEMORY_ALPHA_EN) >>
				'<?xml version="1.0"?><api><error code="badvalue" info="Unrecognized value"/></api>'
		0 * _
		!result.present
	}

	void "returns empty optional when request fails"() {
		when:
		Optional<String> result = templateExpander.expand(TEMPLATE_CALL, MediaWikiSource.MEMORY_ALPHA_EN)

		then:
		1 * blikiConnectorMock.readXML(PARAMS, MediaWikiSource.MEMORY_ALPHA_EN) >> { throw new IllegalStateException('timeout') }
		0 * _
		!result.present
	}

}
