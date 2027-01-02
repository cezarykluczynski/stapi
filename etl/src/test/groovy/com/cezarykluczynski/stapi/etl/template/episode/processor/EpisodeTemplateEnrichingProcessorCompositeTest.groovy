package com.cezarykluczynski.stapi.etl.template.episode.processor

import com.cezarykluczynski.stapi.etl.common.dto.EnrichablePair
import com.cezarykluczynski.stapi.etl.template.episode.dto.EpisodeTemplate
import com.cezarykluczynski.stapi.etl.mediawiki.dto.Page
import spock.lang.Specification

class EpisodeTemplateEnrichingProcessorCompositeTest extends Specification {

	private EpisodeTemplateDatesEnrichingProcessor episodeTemplateDatesEnrichingProcessorMock

	private EpisodeTemplateTitleLanguagesEnrichingProcessor episodeTemplateTitleLanguagesEnrichingProcessorMock

	private EpisodeTemplateExternalLinksEnrichingProcessor episodeTemplateExternalLinksEnrichingProcessorMock

	private EpisodeTemplateEnrichingProcessorComposite episodeTemplateEnrichingProcessorComposite

	void setup() {
		episodeTemplateDatesEnrichingProcessorMock = Mock()
		episodeTemplateTitleLanguagesEnrichingProcessorMock = Mock()
		episodeTemplateExternalLinksEnrichingProcessorMock = Mock()
		episodeTemplateEnrichingProcessorComposite = new EpisodeTemplateEnrichingProcessorComposite(episodeTemplateDatesEnrichingProcessorMock,
				episodeTemplateTitleLanguagesEnrichingProcessorMock, episodeTemplateExternalLinksEnrichingProcessorMock)
	}

	void "passes argument to dependencies"() {
		given:
		Page page = Mock()
		EpisodeTemplate episodeTemplate = Mock()
		EnrichablePair<Page, EpisodeTemplate> enrichablePair = EnrichablePair.of(page, episodeTemplate)

		when:
		episodeTemplateEnrichingProcessorComposite.enrich(enrichablePair)

		then:
		1 * episodeTemplateDatesEnrichingProcessorMock.enrich(enrichablePair)
		1 * episodeTemplateTitleLanguagesEnrichingProcessorMock.enrich(enrichablePair)
		1 * episodeTemplateExternalLinksEnrichingProcessorMock.enrich(enrichablePair)
		0 * _
	}

}
