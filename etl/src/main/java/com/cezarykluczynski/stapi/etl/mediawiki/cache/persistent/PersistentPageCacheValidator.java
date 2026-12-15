package com.cezarykluczynski.stapi.etl.mediawiki.cache.persistent;

import com.cezarykluczynski.stapi.etl.mediawiki.api.enums.MediaWikiSource;
import com.cezarykluczynski.stapi.etl.mediawiki.connector.bliki.BlikiConnector;
import com.cezarykluczynski.stapi.etl.mediawiki.util.constant.ApiParams;
import com.google.common.collect.Lists;
import com.google.common.collect.Maps;
import com.google.common.collect.Sets;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.parser.Parser;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Finds cached pages that changed since they were fetched. A page's {@code touched} timestamp moves on every edit, and also
 * when the page is re-rendered because a template it uses changed, which can change its categories or HTML without an edit.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PersistentPageCacheValidator {

	private static final int TITLES_PER_REQUEST = 50;
	private static final int LOG_PROGRESS_EVERY_REQUESTS = 100;
	// covers a difference between the local clock and the wiki's
	private static final Duration CLOCK_DIFFERENCE_MARGIN = Duration.ofMinutes(1);
	private static final String TITLE = "title";
	private static final String TOUCHED = "touched";

	private final BlikiConnector blikiConnector;

	public Set<String> findStale(MediaWikiSource mediaWikiSource, Map<String, Instant> fetchTimes) {
		Set<String> stale = Sets.newHashSet();
		List<List<String>> batches = Lists.partition(Lists.newArrayList(fetchTimes.keySet()), TITLES_PER_REQUEST);
		for (int i = 0; i < batches.size(); i++) {
			List<String> titles = batches.get(i);
			Map<String, Instant> touchedTimes = queryTouchedTimes(titles, mediaWikiSource);
			for (String title : titles) {
				Instant touched = touchedTimes.get(title);
				if (touched == null || !touched.isBefore(fetchTimes.get(title).minus(CLOCK_DIFFERENCE_MARGIN))) {
					stale.add(title);
				}
			}
			if ((i + 1) % LOG_PROGRESS_EVERY_REQUESTS == 0) {
				log.info("Validated {} of {} pages cached for {}", (i + 1) * TITLES_PER_REQUEST, fetchTimes.size(), mediaWikiSource);
			}
		}
		return stale;
	}

	/**
	 * @return touched time by requested title; titles of missing or invalid pages are absent
	 */
	private Map<String, Instant> queryTouchedTimes(List<String> titles, MediaWikiSource mediaWikiSource) {
		Map<String, String> params = Maps.newHashMap();
		params.put(ApiParams.KEY_ACTION, ApiParams.KEY_ACTION_VALUE_QUERY);
		params.put(ApiParams.KEY_PROP, ApiParams.KEY_PROP_VALUE_INFO);
		params.put(ApiParams.KEY_TITLES, String.join("|", titles));
		Document document = Jsoup.parse(blikiConnector.readXML(params, mediaWikiSource), "", Parser.xmlParser());

		Map<String, String> normalizedTitles = Maps.newHashMap();
		for (Element normalized : document.select("normalized > n")) {
			normalizedTitles.put(normalized.attr("from"), normalized.attr("to"));
		}
		Map<String, Instant> touchedByPageTitle = Maps.newHashMap();
		for (Element page : document.select("pages > page")) {
			if (!page.hasAttr("missing") && !page.hasAttr("invalid") && page.hasAttr(TOUCHED)) {
				try {
					touchedByPageTitle.put(page.attr(TITLE), Instant.parse(page.attr(TOUCHED)));
				} catch (DateTimeParseException e) {
					log.warn("Could not parse touched time {} of page {}", page.attr(TOUCHED), page.attr(TITLE));
				}
			}
		}
		Map<String, Instant> touchedTimes = Maps.newHashMap();
		for (String title : titles) {
			Instant touched = touchedByPageTitle.get(normalizedTitles.getOrDefault(title, title));
			if (touched != null) {
				touchedTimes.put(title, touched);
			}
		}
		return touchedTimes;
	}

}
