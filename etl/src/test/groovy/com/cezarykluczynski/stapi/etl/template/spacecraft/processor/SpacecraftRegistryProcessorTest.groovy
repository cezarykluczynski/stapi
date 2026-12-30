package com.cezarykluczynski.stapi.etl.template.spacecraft.processor

import com.cezarykluczynski.stapi.etl.mediawiki.api.WikitextApi
import spock.lang.Specification
import spock.lang.Unroll

class SpacecraftRegistryProcessorTest extends Specification {

	private static final String WIKITEXT = 'WIKITEXT'
	private static final String WIKITEXT_WITHOUT_LINKS = 'WIKITEXT_WITHOUT_LINKS'
	private static final String WIKITEXT_WITHOUT_LINKS_MULTILINE = 'WIKITEXT_WITHOUT_LINKS<br />MULTILINE'

	private WikitextApi wikitextApiMock

	private SpacecraftRegistryProcessor spacecraftRegistryProcessor

	void setup() {
		wikitextApiMock = Mock()
		spacecraftRegistryProcessor = new SpacecraftRegistryProcessor(wikitextApiMock)
	}

	void "when null is passed, null is returned"() {
		when:
		String registry = spacecraftRegistryProcessor.process(null)

		then:
		0 * _
		registry == null
	}

	void "when empty string is passed, null is returned"() {
		when:
		String registry = spacecraftRegistryProcessor.process('')

		then:
		0 * _
		registry == null
	}

	void "when valid input is passed, result of links removal is returned"() {
		when:
		String registry = spacecraftRegistryProcessor.process(WIKITEXT)

		then:
		1 * wikitextApiMock.getWikitextWithoutLinks(WIKITEXT) >> WIKITEXT_WITHOUT_LINKS
		0 * _
		registry == WIKITEXT_WITHOUT_LINKS
	}

	void "when valid input is passed, and multiline wikitext without links is returned by WikitextApi, first line is returned"() {
		when:
		String registry = spacecraftRegistryProcessor.process(WIKITEXT)

		then:
		1 * wikitextApiMock.getWikitextWithoutLinks(WIKITEXT) >> WIKITEXT_WITHOUT_LINKS_MULTILINE
		0 * _
		registry == WIKITEXT_WITHOUT_LINKS
	}

	@Unroll('returns registry #registry when wikitext without links is #wikitextWithoutLinks')
	void "removes HTML tags and links to footnotes, and uses ordinary slashes"() {
		given:
		wikitextApiMock.getWikitextWithoutLinks(WIKITEXT) >> wikitextWithoutLinks

		expect:
		spacecraftRegistryProcessor.process(WIKITEXT) == registry

		where:
		wikitextWithoutLinks                                          | registry
		'NCC-1701<tt>\u2044</tt>7'                                    | 'NCC-1701/7'
		'NCC-1701 <tt>\u2044</tt> 7'                                  | 'NCC-1701/7'
		'NCC-1701<tt>\\</tt><sup>5</sup><sub>A</sub>'                 | 'NCC-1701\\5A'
		'NX-59650<sup>\u2193</sup><br>NX-74913<sup>\u2193</sup>'      | 'NX-59650'
		'05 / 07'                                                     | '05 / 07'
		'<sup>\u2193</sup>'                                           | null
	}

}
