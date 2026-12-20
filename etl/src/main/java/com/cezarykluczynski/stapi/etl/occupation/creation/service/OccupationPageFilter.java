package com.cezarykluczynski.stapi.etl.occupation.creation.service;

import com.cezarykluczynski.stapi.etl.common.processor.CategoryTitlesExtractingProcessor;
import com.cezarykluczynski.stapi.etl.common.service.CategorySortingService;
import com.cezarykluczynski.stapi.etl.mediawiki.dto.Page;
import com.cezarykluczynski.stapi.etl.template.common.service.AbstractMediaWikiPageFilter;
import com.cezarykluczynski.stapi.etl.template.common.service.MediaWikiPageFilterConfiguration;
import com.cezarykluczynski.stapi.etl.util.constant.CategoryTitle;
import com.cezarykluczynski.stapi.etl.util.constant.CategoryTitles;
import com.google.common.collect.Sets;
import lombok.Getter;
import org.apache.commons.collections.CollectionUtils;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Set;

@Service
public class OccupationPageFilter extends AbstractMediaWikiPageFilter {

	private static final Set<String> INVALID_TITLES = Sets.newHashSet("Commando", "Occupational hazard", "Prostitution", "Public relations",
			"Long-term Medical Holographic program");
	private static final Set<String> INVALID_SUFFIXES = Sets.newHashSet(" crew", " line", " organization", " team");
	private static final Set<String> INVALID_CATEGORIES = Sets.newHashSet(CategoryTitle.LISTS);
	// redirects to the same page as another, more general one
	private static final Set<String> INVALID_REDIRECTS = Sets.newHashSet("Axe murderer");
	// pages like "Scientist" are on top of categories for people, and still are occupations; titles in wikitext are with spaces
	private static final List<String> INVALID_CATEGORIES_TO_BE_SORTED_ON_TOP_OF = CategoryTitles.OCCUPATIONS.stream()
			.map(categoryTitle -> categoryTitle.replace('_', ' '))
			.toList();

	private final Set<Long> redirectTargetsPageIds = Sets.newHashSet();

	@Getter
	private final CategorySortingService categorySortingService;

	@Getter
	private final CategoryTitlesExtractingProcessor categoryTitlesExtractingProcessor;

	public OccupationPageFilter(CategorySortingService categorySortingService, CategoryTitlesExtractingProcessor categoryTitlesExtractingProcessor) {
		super(MediaWikiPageFilterConfiguration.builder()
				.invalidTitles(INVALID_TITLES)
				.invalidSuffixes(INVALID_SUFFIXES)
				.invalidCategories(INVALID_CATEGORIES)
				.invalidCategoriesToBeSortedOnTopOf(INVALID_CATEGORIES_TO_BE_SORTED_ON_TOP_OF)
				.build());
		this.categorySortingService = categorySortingService;
		this.categoryTitlesExtractingProcessor = categoryTitlesExtractingProcessor;
	}

	@Override
	public boolean shouldBeFilteredOut(Page page) {
		return page.getRedirectPath().isEmpty() ? super.shouldBeFilteredOut(page) : shouldRedirectBeFilteredOut(page);
	}

	// a page can only be saved as one occupation: its own when it is in categories for occupations, otherwise the first one that redirects to it
	private synchronized boolean shouldRedirectBeFilteredOut(Page page) {
		return INVALID_REDIRECTS.contains(page.getRedirectPath().getLast().getTitle())
				|| CollectionUtils.containsAny(categoryTitlesExtractingProcessor.process(page.getCategories()), CategoryTitles.OCCUPATIONS)
				|| !redirectTargetsPageIds.add(page.getPageId());
	}

}
