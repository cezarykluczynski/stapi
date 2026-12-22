package com.cezarykluczynski.stapi.etl.comics.creation.processor;

import com.cezarykluczynski.stapi.etl.common.processor.CategoryTitlesExtractingProcessor;
import com.cezarykluczynski.stapi.etl.mediawiki.dto.Page;
import com.cezarykluczynski.stapi.etl.util.constant.CategoryTitle;
import lombok.RequiredArgsConstructor;
import org.apache.commons.collections.CollectionUtils;
import org.springframework.batch.infrastructure.item.ItemProcessor;
import org.springframework.stereotype.Service;

import java.util.Set;

/**
 * Categories of publishers, from which comics are read, also have collections and series. They are left to their own steps, which
 * process their pages with the same processors as comics, so this filter is only a part of the comics step.
 */
@Service
@RequiredArgsConstructor
public class ComicsCollectionsAndSeriesFilteringProcessor implements ItemProcessor<Page, Page> {

	private static final Set<String> COLLECTIONS_AND_SERIES_CATEGORIES = Set.of(CategoryTitle.COMIC_COLLECTIONS,
			CategoryTitle.PHOTONOVELS_COLLECTIONS, CategoryTitle.COMIC_SERIES, CategoryTitle.PHOTONOVEL_SERIES);

	private final CategoryTitlesExtractingProcessor categoryTitlesExtractingProcessor;

	@Override
	public Page process(Page item) {
		return CollectionUtils.containsAny(categoryTitlesExtractingProcessor.process(item.getCategories()), COLLECTIONS_AND_SERIES_CATEGORIES)
				? null : item;
	}

}
