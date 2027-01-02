package com.cezarykluczynski.stapi.etl.template.episode.processor;

import com.cezarykluczynski.stapi.etl.common.dto.EnrichablePair;
import com.cezarykluczynski.stapi.etl.common.processor.ItemEnrichingProcessor;
import com.cezarykluczynski.stapi.etl.mediawiki.dto.Page;
import com.cezarykluczynski.stapi.etl.template.episode.dto.EpisodeTemplate;
import org.springframework.stereotype.Service;

@Service
public class EpisodeTemplateEnrichingProcessorComposite implements ItemEnrichingProcessor<EnrichablePair<Page, EpisodeTemplate>> {

	private final EpisodeTemplateDatesEnrichingProcessor episodeTemplateDatesEnrichingProcessor;

	private final EpisodeTemplateTitleLanguagesEnrichingProcessor episodeTemplateTitleLanguagesEnrichingProcessor;

	private final EpisodeTemplateExternalLinksEnrichingProcessor episodeTemplateExternalLinksEnrichingProcessor;

	public EpisodeTemplateEnrichingProcessorComposite(EpisodeTemplateDatesEnrichingProcessor episodeTemplateDatesEnrichingProcessor,
			EpisodeTemplateTitleLanguagesEnrichingProcessor episodeTemplateTitleLanguagesEnrichingProcessor,
			EpisodeTemplateExternalLinksEnrichingProcessor episodeTemplateExternalLinksEnrichingProcessor) {
		this.episodeTemplateDatesEnrichingProcessor = episodeTemplateDatesEnrichingProcessor;
		this.episodeTemplateTitleLanguagesEnrichingProcessor = episodeTemplateTitleLanguagesEnrichingProcessor;
		this.episodeTemplateExternalLinksEnrichingProcessor = episodeTemplateExternalLinksEnrichingProcessor;
	}

	@Override
	public void enrich(EnrichablePair<Page, EpisodeTemplate> enrichablePair) throws Exception {
		episodeTemplateDatesEnrichingProcessor.enrich(enrichablePair);
		episodeTemplateTitleLanguagesEnrichingProcessor.enrich(enrichablePair);
		episodeTemplateExternalLinksEnrichingProcessor.enrich(enrichablePair);
	}
}
