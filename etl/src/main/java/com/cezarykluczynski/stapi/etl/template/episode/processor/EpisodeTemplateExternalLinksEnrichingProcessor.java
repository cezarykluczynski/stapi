package com.cezarykluczynski.stapi.etl.template.episode.processor;

import com.cezarykluczynski.stapi.etl.common.dto.EnrichablePair;
import com.cezarykluczynski.stapi.etl.common.processor.ItemEnrichingProcessor;
import com.cezarykluczynski.stapi.etl.mediawiki.dto.Page;
import com.cezarykluczynski.stapi.etl.template.common.service.ExternalLinksExtractor;
import com.cezarykluczynski.stapi.etl.template.episode.dto.EpisodeTemplate;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class EpisodeTemplateExternalLinksEnrichingProcessor implements ItemEnrichingProcessor<EnrichablePair<Page, EpisodeTemplate>> {

	private final ExternalLinksExtractor externalLinksExtractor;

	@Override
	public void enrich(EnrichablePair<Page, EpisodeTemplate> enrichablePair) throws Exception {
		enrichablePair.getOutput().getEpisodeStub().getExternalLinks()
				.addAll(externalLinksExtractor.extractEpisodeOrMovieLinks(enrichablePair.getInput()));
	}

}
