package com.cezarykluczynski.stapi.etl.title.creation.processor.list;

import com.cezarykluczynski.stapi.etl.mediawiki.api.dto.PageSection;
import com.cezarykluczynski.stapi.etl.mediawiki.dto.Page;
import com.google.common.collect.Lists;
import com.google.common.collect.Sets;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Set;

@Service
public class TitleListPageProcessor {

	private static final String RANKS = " ranks";
	private static final String MACOS = "MACOs";
	private static final Set<String> PAGE_SECTIONS_TO_FILTER_OUT = Sets.newHashSet("Enlisted personnel", "Background information", "External link",
			"External links", "Appendices", "See also", "Appendix", "Rank insignia", "Romulan military", "Tal Shiar");

	private final TitleListSectionProcessor titleListSectionProcessor;


	public TitleListPageProcessor(TitleListSectionProcessor titleListSectionProcessor) {
		this.titleListSectionProcessor = titleListSectionProcessor;
	}

	public void process(Page item) {
		String organization = StringUtils.substringBefore(item.getTitle(), RANKS);

		List<PageSection> pageSectionList = getSectionsWithoutSubsections(removeFilteredOut(item.getSections()));

		for (int i = 0; i < pageSectionList.size(); i++) {
			PageSection pageSection = pageSectionList.get(i);

			if (!MACOS.equals(pageSection.getText())) {
				titleListSectionProcessor.process(item, pageSection, organization, i);
			}
		}
	}

	private static List<PageSection> removeFilteredOut(List<PageSection> pageSections) {
		List<PageSection> result = Lists.newArrayList();
		Integer filteredOutLevel = null;

		for (PageSection pageSection : pageSections) {
			if (pageSection.getLevel() == null || filteredOutLevel != null && pageSection.getLevel() > filteredOutLevel) {
				continue;
			}

			// subsections of a filtered out section are not titles either
			filteredOutLevel = PAGE_SECTIONS_TO_FILTER_OUT.contains(pageSection.getText()) ? pageSection.getLevel() : null;
			if (filteredOutLevel == null) {
				result.add(pageSection);
			}
		}

		return result;
	}

	// titles can be on different levels of the same page, like on "Bajoran ranks"
	private static List<PageSection> getSectionsWithoutSubsections(List<PageSection> pageSections) {
		List<PageSection> result = Lists.newArrayList();

		for (int i = 0; i < pageSections.size(); i++) {
			boolean isLast = i == pageSections.size() - 1;
			if (isLast || pageSections.get(i + 1).getLevel() <= pageSections.get(i).getLevel()) {
				result.add(pageSections.get(i));
			}
		}

		return result;
	}

}
