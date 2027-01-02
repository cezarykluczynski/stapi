package com.cezarykluczynski.stapi.etl.template.episode.processor

import com.cezarykluczynski.stapi.etl.common.dto.EnrichablePair
import com.cezarykluczynski.stapi.etl.mediawiki.dto.Page
import com.cezarykluczynski.stapi.etl.template.common.service.ExternalLinksExtractor
import com.cezarykluczynski.stapi.etl.template.episode.dto.EpisodeTemplate
import com.cezarykluczynski.stapi.model.episode.entity.Episode
import com.cezarykluczynski.stapi.model.external_link.entity.ExternalLink
import spock.lang.Specification

class EpisodeTemplateExternalLinksEnrichingProcessorTest extends Specification {

	private ExternalLinksExtractor externalLinksExtractorMock

	private EpisodeTemplateExternalLinksEnrichingProcessor episodeTemplateExternalLinksEnrichingProcessor

	void setup() {
		externalLinksExtractorMock = Mock()
		episodeTemplateExternalLinksEnrichingProcessor = new EpisodeTemplateExternalLinksEnrichingProcessor(externalLinksExtractorMock)
	}

	void "adds links, each of them once"() {
		given:
		Page page = new Page()
		EpisodeTemplate episodeTemplate = new EpisodeTemplate(episodeStub: new Episode())

		when:
		episodeTemplateExternalLinksEnrichingProcessor.enrich(EnrichablePair.of(page, episodeTemplate))

		then:
		1 * externalLinksExtractorMock.extractEpisodeOrMovieLinks(page) >> [
				new ExternalLink(link: 'A'), new ExternalLink(link: 'B'), new ExternalLink(link: 'A')]
		0 * _
		episodeTemplate.episodeStub.externalLinks*.link.sort() == ['A', 'B']
	}

}
