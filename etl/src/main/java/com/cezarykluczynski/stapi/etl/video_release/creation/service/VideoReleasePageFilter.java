package com.cezarykluczynski.stapi.etl.video_release.creation.service;

import com.cezarykluczynski.stapi.etl.common.service.CategorySortingService;
import com.cezarykluczynski.stapi.etl.mediawiki.dto.Page;
import com.cezarykluczynski.stapi.etl.template.common.service.AbstractMediaWikiPageFilter;
import com.cezarykluczynski.stapi.etl.template.common.service.MediaWikiPageFilterConfiguration;
import com.google.common.collect.Sets;
import lombok.Getter;
import org.springframework.stereotype.Service;

import java.util.Set;

@Service
public class VideoReleasePageFilter extends AbstractMediaWikiPageFilter {

	private static final Set<String> INVALID_TITLES = Sets.newHashSet("Star Trek: Fan Collective");
	private static final Set<String> INVALID_PREFIXES = Sets.newHashSet("Star Trek films (");

	private static final Set<String> VALID_TITLES = Sets.newHashSet("Star Trek: The Animated Series (DVD)"); // release sorted like a list

	@Getter
	private final CategorySortingService categorySortingService;

	public VideoReleasePageFilter(CategorySortingService categorySortingService) {
		super(MediaWikiPageFilterConfiguration.builder()
				.skipRedirects(true)
				.invalidTitles(INVALID_TITLES)
				.invalidPrefixes(INVALID_PREFIXES)
				.skipPagesSortedOnTopOfAnyCategory(true)
				.build());
		this.categorySortingService = categorySortingService;
	}

	@Override
	public boolean shouldBeFilteredOut(Page page) {
		return !VALID_TITLES.contains(page.getTitle()) && super.shouldBeFilteredOut(page);
	}

}
