package com.cezarykluczynski.stapi.etl.common.service.step.check.tool;

import com.cezarykluczynski.stapi.etl.mediawiki.api.enums.MediaWikiSource;
import com.cezarykluczynski.stapi.etl.mediawiki.connector.bliki.BlikiConnector;
import lombok.RequiredArgsConstructor;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.nodes.TextNode;
import org.jsoup.parser.Parser;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Reads pages and their revisions from the wikis, with the same pauses between requests as the ETL.
 */
@Service
@RequiredArgsConstructor
public class WikiRevisionReader {

	private static final String ACTION = "action";
	private static final String QUERY = "query";
	private static final String PROPERTIES = "prop";
	private static final String REVISION_PROPERTIES = "rvprop";
	private static final String REVISION = "rev";
	private static final String COMPARE = "compare";
	private static final String NOT_FOUND = "not found";
	private static final String TITLES = "titles";
	private static final String TITLE = "title";
	private static final String TIMESTAMP = "timestamp";
	private static final String REVISION_ID = "revid";
	private static final String NEW_LINE = "\n";

	private final BlikiConnector blikiConnector;

	public static MediaWikiSource toSource(String wiki) {
		return switch (wiki) {
			case "MA" -> MediaWikiSource.MEMORY_ALPHA_EN;
			case "MB" -> MediaWikiSource.MEMORY_BETA_EN;
			default -> throw new IllegalArgumentException("wiki has to be MA or MB.");
		};
	}

	/**
	 * @param revision revision to read, 0 for the newest one
	 */
	public String readPage(String title, long revision, MediaWikiSource mediaWikiSource) {
		Map<String, String> params = new HashMap<>(Map.of(ACTION, QUERY, PROPERTIES, "revisions|categories",
				REVISION_PROPERTIES, "ids|timestamp|content", "rvslots", "main", "cllimit", "100"));
		if (revision > 0) {
			params.put("revids", String.valueOf(revision));
		} else {
			params.put(TITLES, title);
			params.put("redirects", "1");
		}
		Document document = read(params, mediaWikiSource);
		Element element = document.selectFirst(REVISION);
		if (element == null) {
			return NOT_FOUND;
		}
		String redirects = document.select("redirects > r").stream()
				.map(redirect -> String.format("Redirected from %s to %s.%n", redirect.attr("from"), redirect.attr("to")))
				.collect(Collectors.joining());
		String categories = document.select("categories > cl").stream()
				.map(category -> category.attr(TITLE))
				.collect(Collectors.joining(", "));
		String wikitext = element.select("slot").textNodes().stream()
				.map(TextNode::getWholeText)
				.collect(Collectors.joining());
		return String.format("%s%s, revision %s of %s%nCategories: %s%n%n%s", redirects, document.select("page").attr(TITLE),
				element.attr(REVISION_ID), element.attr(TIMESTAMP), categories, wikitext);
	}

	public String readHistory(String title, LocalDate since, MediaWikiSource mediaWikiSource) {
		Document document = read(Map.of(ACTION, QUERY, PROPERTIES, "revisions", REVISION_PROPERTIES,
				"ids|timestamp|size|comment", "rvlimit", "50", "rvend", since + "T00:00:00Z", TITLES, title), mediaWikiSource);
		if (document.selectFirst("page[missing]") != null) {
			return NOT_FOUND;
		}
		List<Element> revisions = document.select(REVISION);
		if (revisions.isEmpty()) {
			return String.format("%s has no revisions since %s, so it has not changed.", title, since);
		}
		String list = revisions.stream()
				.map(revision -> String.format("revision %s of %s, %s bytes: %s", revision.attr(REVISION_ID), revision.attr(TIMESTAMP),
						revision.attr("size"), revision.attr("comment")))
				.collect(Collectors.joining(NEW_LINE));
		String previousRevision = revisions.getLast().attr("parentid");
		if ("0".equals(previousRevision)) {
			return list + "\n\nThe page was created in the oldest of these revisions.";
		}
		return list + "\n\nChanged by all of them together:\n"
				+ readChanges(previousRevision, revisions.getFirst().attr(REVISION_ID), mediaWikiSource);
	}

	private String readChanges(String fromRevision, String toRevision, MediaWikiSource mediaWikiSource) {
		Document document = read(Map.of(ACTION, COMPARE, "fromrev", fromRevision, "torev", toRevision), mediaWikiSource);
		// the API returns table rows without a table
		Document changes = Jsoup.parse("<table>" + document.select(COMPARE).text() + "</table>");
		return changes.select("td.diff-deletedline, td.diff-addedline").stream()
				.map(line -> (line.hasClass("diff-addedline") ? "+ " : "- ") + line.wholeText().strip())
				.collect(Collectors.joining(NEW_LINE));
	}

	private Document read(Map<String, String> params, MediaWikiSource mediaWikiSource) {
		return Jsoup.parse(blikiConnector.readXML(params, mediaWikiSource), Parser.xmlParser());
	}

}
