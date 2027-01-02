package com.cezarykluczynski.stapi.etl.template.actor.processor;

import com.cezarykluczynski.stapi.etl.common.dto.EnrichablePair;
import com.cezarykluczynski.stapi.etl.common.processor.ItemEnrichingProcessor;
import com.cezarykluczynski.stapi.etl.mediawiki.dto.Page;
import com.cezarykluczynski.stapi.etl.template.actor.dto.ActorTemplate;
import com.cezarykluczynski.stapi.etl.template.common.service.ExternalLinksExtractor;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class ActorTemplateExternalLinksEnrichingProcessor implements ItemEnrichingProcessor<EnrichablePair<Page, ActorTemplate>> {

	private final ExternalLinksExtractor externalLinksExtractor;

	@Override
	public void enrich(EnrichablePair<Page, ActorTemplate> enrichablePair) throws Exception {
		enrichablePair.getOutput().getExternalLinks().addAll(externalLinksExtractor.extractPersonLinks(enrichablePair.getInput()));
	}

}
