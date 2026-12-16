package com.cezarykluczynski.stapi.etl.template.common.processor;

import com.cezarykluczynski.stapi.etl.mediawiki.api.TemplateExpander;
import com.cezarykluczynski.stapi.etl.mediawiki.api.enums.MediaWikiSource;
import com.cezarykluczynski.stapi.etl.mediawiki.dto.Template;
import com.google.common.primitives.Ints;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections.CollectionUtils;
import org.springframework.batch.infrastructure.item.ItemProcessor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class NumberOfEpisodesProcessor implements ItemProcessor<Template.Part, Integer> {

	private final TemplateExpander templateExpander;

	@Override
	public Integer process(Template.Part item) throws Exception {
		final List<Template> templates = item.getTemplates();
		if (CollectionUtils.isEmpty(templates)) {
			if (item.getValue() != null) {
				Integer maybeNumberOfEpisodes = Ints.tryParse(item.getValue());
				if (maybeNumberOfEpisodes != null) {
					return maybeNumberOfEpisodes;
				}
			}
			log.warn("No templates found for item {}, returning null number of episodes.", item);
			return null;
		}

		// constants like {{Const/nEpisodesDIS}} count the pages in a category or sum up other constants, so only MediaWiki
		// can tell their value
		final String templateCall = "{{" + templates.get(0).getOriginalTitle() + "}}";
		Integer numberOfEpisodes = templateExpander.expand(templateCall, MediaWikiSource.MEMORY_ALPHA_EN)
				.map(Ints::tryParse)
				.orElse(null);
		if (numberOfEpisodes == null) {
			log.warn("Could not get number of episodes from template part {}.", item);
		}
		return numberOfEpisodes;
	}

}
