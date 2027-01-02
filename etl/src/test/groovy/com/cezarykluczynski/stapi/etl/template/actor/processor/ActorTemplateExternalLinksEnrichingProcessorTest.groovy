package com.cezarykluczynski.stapi.etl.template.actor.processor

import com.cezarykluczynski.stapi.etl.common.dto.EnrichablePair
import com.cezarykluczynski.stapi.etl.mediawiki.dto.Page
import com.cezarykluczynski.stapi.etl.template.actor.dto.ActorTemplate
import com.cezarykluczynski.stapi.etl.template.common.service.ExternalLinksExtractor
import com.cezarykluczynski.stapi.model.external_link.entity.ExternalLink
import spock.lang.Specification

class ActorTemplateExternalLinksEnrichingProcessorTest extends Specification {

	private ExternalLinksExtractor externalLinksExtractorMock

	private ActorTemplateExternalLinksEnrichingProcessor actorTemplateExternalLinksEnrichingProcessor

	void setup() {
		externalLinksExtractorMock = Mock()
		actorTemplateExternalLinksEnrichingProcessor = new ActorTemplateExternalLinksEnrichingProcessor(externalLinksExtractorMock)
	}

	void "adds links, each of them once"() {
		given:
		Page page = new Page()
		ActorTemplate actorTemplate = new ActorTemplate()

		when:
		actorTemplateExternalLinksEnrichingProcessor.enrich(EnrichablePair.of(page, actorTemplate))

		then:
		1 * externalLinksExtractorMock.extractPersonLinks(page) >> [
				new ExternalLink(link: 'A'), new ExternalLink(link: 'B'), new ExternalLink(link: 'A')]
		0 * _
		actorTemplate.externalLinks*.link.sort() == ['A', 'B']
	}

}
