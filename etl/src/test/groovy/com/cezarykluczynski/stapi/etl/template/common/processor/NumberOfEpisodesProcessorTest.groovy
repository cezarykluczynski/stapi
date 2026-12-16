package com.cezarykluczynski.stapi.etl.template.common.processor

import com.cezarykluczynski.stapi.etl.mediawiki.api.TemplateExpander
import com.cezarykluczynski.stapi.etl.mediawiki.api.enums.MediaWikiSource
import com.cezarykluczynski.stapi.etl.mediawiki.dto.Template
import spock.lang.Specification

class NumberOfEpisodesProcessorTest extends Specification {

	private static final String ORIGINAL_TITLE = 'Const/nEpisodesDIS'
	private static final String TEMPLATE_CALL = '{{Const/nEpisodesDIS}}'

	private TemplateExpander templateExpanderMock
	private NumberOfEpisodesProcessor numberOfEpisodesProcessor

	void setup() {
		templateExpanderMock = Mock()
		numberOfEpisodesProcessor = new NumberOfEpisodesProcessor(templateExpanderMock)
	}

	void "returns null for empty template list"() {
		expect:
		numberOfEpisodesProcessor.process(new Template.Part()) == null
	}

	void "returns null when expanded template is not a number"() {
		given:
		Template.Part item = new Template.Part(templates: [new Template(originalTitle: ORIGINAL_TITLE)])

		when:
		Integer numberOfEpisodes = numberOfEpisodesProcessor.process(item)

		then:
		1 * templateExpanderMock.expand(TEMPLATE_CALL, MediaWikiSource.MEMORY_ALPHA_EN) >> Optional.of('(3 are feature-length)')
		0 * _
		numberOfEpisodes == null
	}

	void "returns null when template could not be expanded"() {
		given:
		Template.Part item = new Template.Part(templates: [new Template(originalTitle: ORIGINAL_TITLE)])

		when:
		Integer numberOfEpisodes = numberOfEpisodesProcessor.process(item)

		then:
		1 * templateExpanderMock.expand(TEMPLATE_CALL, MediaWikiSource.MEMORY_ALPHA_EN) >> Optional.empty()
		0 * _
		numberOfEpisodes == null
	}

	void "returns number of episodes from expanded template"() {
		given:
		Template.Part item = new Template.Part(templates: [new Template(originalTitle: ORIGINAL_TITLE), new Template(originalTitle: 'small')])

		when:
		Integer numberOfEpisodes = numberOfEpisodesProcessor.process(item)

		then:
		1 * templateExpanderMock.expand(TEMPLATE_CALL, MediaWikiSource.MEMORY_ALPHA_EN) >> Optional.of('65')
		0 * _
		numberOfEpisodes == 65
	}

	void "returns number of episodes from template part value"() {
		given:
		Template.Part item = new Template.Part(value: '23')

		when:
		Integer numberOfEpisodes = numberOfEpisodesProcessor.process(item)

		then:
		0 * _
		numberOfEpisodes == 23
	}

}
