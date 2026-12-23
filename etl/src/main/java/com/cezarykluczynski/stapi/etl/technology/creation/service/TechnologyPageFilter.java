package com.cezarykluczynski.stapi.etl.technology.creation.service;

import com.cezarykluczynski.stapi.etl.common.service.CategorySortingService;
import com.cezarykluczynski.stapi.etl.mediawiki.dto.Page;
import com.cezarykluczynski.stapi.etl.template.common.service.AbstractMediaWikiPageFilter;
import com.cezarykluczynski.stapi.etl.template.common.service.MediaWikiPageFilterConfiguration;
import com.cezarykluczynski.stapi.etl.util.constant.CategoryTitles;
import com.google.common.collect.Lists;
import com.google.common.collect.Sets;
import lombok.Getter;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Set;

@Service
public class TechnologyPageFilter extends AbstractMediaWikiPageFilter {

	private static final List<String> INVALID_TITLES = Lists.newArrayList("Canteen", "Computer expert", "Device", "Diagnosis", "Electronics",
			"Fan mail", "Identification", "Instruction", "Machine", "Optronics", "Root", "Series", "Temporal arms race", "Utensil");

	// technology sorted like a list
	private static final Set<String> VALID_TITLES = Sets.newHashSet("Container", "Database", "Phylum search mode");

	@Getter
	private final CategorySortingService categorySortingService;

	public TechnologyPageFilter(CategorySortingService categorySortingService) {
		super(MediaWikiPageFilterConfiguration.builder()
				.skipRedirects(true)
				.invalidTitles(INVALID_TITLES)
				.invalidCategoriesToBeSortedOnTopOf(CategoryTitles.TECHNOLOGY)
				.build());
		this.categorySortingService = categorySortingService;
	}

	@Override
	public boolean shouldBeFilteredOut(Page page) {
		return !VALID_TITLES.contains(page.getTitle()) && super.shouldBeFilteredOut(page);
	}

}
