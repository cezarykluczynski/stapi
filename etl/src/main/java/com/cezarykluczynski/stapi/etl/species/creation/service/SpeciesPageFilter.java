package com.cezarykluczynski.stapi.etl.species.creation.service;

import com.cezarykluczynski.stapi.etl.common.processor.CategoryTitlesExtractingProcessor;
import com.cezarykluczynski.stapi.etl.common.service.CategorySortingService;
import com.cezarykluczynski.stapi.etl.mediawiki.dto.Page;
import com.cezarykluczynski.stapi.etl.template.common.service.MediaWikiPageFilter;
import com.cezarykluczynski.stapi.etl.util.constant.CategoryTitle;
import com.cezarykluczynski.stapi.etl.util.constant.CategoryTitles;
import com.cezarykluczynski.stapi.util.constant.PageTitle;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class SpeciesPageFilter implements MediaWikiPageFilter {

	private static final String UNNAMED_PREFIX = "Unnamed";

	private final CategoryTitlesExtractingProcessor categoryTitlesExtractingProcessor;

	private final CategorySortingService categorySortingService;

	public SpeciesPageFilter(CategoryTitlesExtractingProcessor categoryTitlesExtractingProcessor, CategorySortingService categorySortingService) {
		this.categoryTitlesExtractingProcessor = categoryTitlesExtractingProcessor;
		this.categorySortingService = categorySortingService;
	}

	@Override
	public boolean shouldBeFilteredOut(Page page) {
		// pages with titles like "Unnamed species" are lists, even when they are not in the category for lists
		if (!page.getRedirectPath().isEmpty() || PageTitle.ENDANGERED_SPECIES.equals(page.getTitle())
				|| StringUtils.startsWith(page.getTitle(), UNNAMED_PREFIX)) {
			return true;
		}

		List<String> categoryTitleList = categoryTitlesExtractingProcessor.process(page.getCategories());

		if (categoryTitleList.contains(CategoryTitle.LISTS) || categoryTitleList.contains(CategoryTitle.BIOLOGY) || categoryTitleList.stream()
				.anyMatch(categoryTitle -> categoryTitle.startsWith(UNNAMED_PREFIX) && !categoryTitle.equals(CategoryTitle.UNNAMED_SPECIES))) {
			return true;
		}

		return categorySortingService.isSortedOnTopOfAnyOfCategories(page, CategoryTitles.SPECIES);
	}

}
