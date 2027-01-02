package com.cezarykluczynski.stapi.etl.template.movie.processor

import com.cezarykluczynski.stapi.etl.common.dto.EnrichablePair
import com.cezarykluczynski.stapi.etl.mediawiki.dto.Page
import com.cezarykluczynski.stapi.etl.template.common.service.ExternalLinksExtractor
import com.cezarykluczynski.stapi.etl.template.movie.dto.MovieTemplate
import com.cezarykluczynski.stapi.model.movie.entity.Movie
import com.cezarykluczynski.stapi.model.external_link.entity.ExternalLink
import spock.lang.Specification

class MovieTemplateExternalLinksEnrichingProcessorTest extends Specification {

	private ExternalLinksExtractor externalLinksExtractorMock

	private MovieTemplateExternalLinksEnrichingProcessor movieTemplateExternalLinksEnrichingProcessor

	void setup() {
		externalLinksExtractorMock = Mock()
		movieTemplateExternalLinksEnrichingProcessor = new MovieTemplateExternalLinksEnrichingProcessor(externalLinksExtractorMock)
	}

	void "adds links, each of them once"() {
		given:
		Page page = new Page()
		MovieTemplate movieTemplate = new MovieTemplate(movieStub: new Movie())

		when:
		movieTemplateExternalLinksEnrichingProcessor.enrich(EnrichablePair.of(page, movieTemplate))

		then:
		1 * externalLinksExtractorMock.extractEpisodeOrMovieLinks(page) >> [
				new ExternalLink(link: 'A'), new ExternalLink(link: 'B'), new ExternalLink(link: 'A')]
		0 * _
		movieTemplate.movieStub.externalLinks*.link.sort() == ['A', 'B']
	}

}
