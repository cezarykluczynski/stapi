package com.cezarykluczynski.stapi.etl.template.common.service;

import com.cezarykluczynski.stapi.etl.mediawiki.api.WikitextApi;
import com.cezarykluczynski.stapi.etl.mediawiki.api.dto.PageSection;
import com.cezarykluczynski.stapi.etl.mediawiki.dto.Page;
import com.cezarykluczynski.stapi.model.external_link.entity.ExternalLink;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.function.Predicate;

/**
 * Reads links from the "External links" section of a page, and leaves out types of links that are not about the subject of the page.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ExternalLinksExtractor {

	private static final List<String> SECTION_ANCHORS = List.of("External_links", "External_Links", "External_link", "External_links;",
			"External_links:", "External_Links:", "External_links=", "External_linkst");

	private final WikitextApi wikitextApi;
	private final ExternalLinkFilter externalLinkFilter;

	public List<ExternalLink> extractPersonLinks(Page page) {
		return extract(page, externalLinkFilter::isPersonLink);
	}

	public List<ExternalLink> extractEpisodeOrMovieLinks(Page page) {
		return extract(page, externalLinkFilter::isEpisodeOrMovieLink);
	}

	private List<ExternalLink> extract(Page page, Predicate<ExternalLink> filter) {
		List<PageSection> externalLinksSections = page.getSections()
				.stream()
				.filter(pageSection -> isExternalLinksSection(pageSection, page))
				.toList();

		if (externalLinksSections.size() > 1) {
			log.warn("More than one external links section found for page {}", page.getTitle());
		}

		return externalLinksSections.stream()
				.flatMap(pageSection -> wikitextApi.getExternalLinksFromWikitext(pageSection.getWikitext(), page).stream())
				.filter(filter)
				.toList();
	}

	private boolean isExternalLinksSection(PageSection pageSection, Page page) {
		String anchor = pageSection.getAnchor();
		boolean anchorMatches = anchor != null && SECTION_ANCHORS.contains(anchor);
		if (!anchorMatches && StringUtils.containsIgnoreCase(anchor, "external") && StringUtils.containsIgnoreCase(anchor, "link")) {
			log.info("Section {} of page {} is a candidate for external links, but not an exact match.", anchor, page.getTitle());
		}
		return anchorMatches;
	}

}
