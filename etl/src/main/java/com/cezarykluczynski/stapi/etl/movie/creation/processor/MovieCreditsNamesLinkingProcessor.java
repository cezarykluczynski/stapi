package com.cezarykluczynski.stapi.etl.movie.creation.processor;

import com.cezarykluczynski.stapi.etl.mediawiki.api.WikitextApi;
import com.cezarykluczynski.stapi.etl.mediawiki.api.dto.PageLink;
import com.cezarykluczynski.stapi.etl.mediawiki.dto.Page;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Some credits pages link a name only where it appears first, usually in the opening credits. Links the same names in the cast.
 */
@Service
@RequiredArgsConstructor
public class MovieCreditsNamesLinkingProcessor {

	private static final String NEW_LINE = "\n";
	private static final String CHARACTER_PERFORMER_SEPARATOR = "&ndash;";
	private static final String LIST_MARKUP = "*: ";

	private final WikitextApi wikitextApi;

	public String process(String castWikitext, Page creditsPage) {
		List<PageLink> creditsPageLinks = wikitextApi.getPageLinksFromWikitext(creditsPage.getWikitext());
		return Arrays.stream(castWikitext.split(NEW_LINE))
				.map(line -> linkNamesInLine(line, creditsPageLinks))
				.collect(Collectors.joining(NEW_LINE));
	}

	private String linkNamesInLine(String line, List<PageLink> creditsPageLinks) {
		if (!line.contains(CHARACTER_PERFORMER_SEPARATOR)) {
			return line;
		}
		return Arrays.stream(line.split(CHARACTER_PERFORMER_SEPARATOR))
				.map(name -> linkName(name, creditsPageLinks))
				.collect(Collectors.joining(CHARACTER_PERFORMER_SEPARATOR));
	}

	private String linkName(String wikitext, List<PageLink> creditsPageLinks) {
		String name = StringUtils.strip(wikitext, LIST_MARKUP);
		if (StringUtils.isBlank(name) || !wikitextApi.getPageLinksFromWikitext(wikitext).isEmpty()) {
			return wikitext;
		}
		return creditsPageLinks.stream()
				.filter(pageLink -> name.equals(pageLink.getTitle()) || name.equals(pageLink.getDescription()))
				.findFirst()
				.map(pageLink -> wikitext.replace(name, String.format("[[%s|%s]]", pageLink.getTitle(), name)))
				.orElse(wikitext);
	}

}
