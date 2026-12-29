package com.cezarykluczynski.stapi.etl.mediawiki.cache.persistent;

import com.google.common.collect.Lists;

import java.time.Instant;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Cached pages of one source with the times they were fetched at, and which of them were not validated yet in this process.
 */
class PersistentPageCacheManifest {

	private final Map<String, Instant> fetchTimes;
	private final Map<String, List<String>> groups = new HashMap<>();

	/**
	 * @param validated whether pages have to be validated before they are used
	 */
	PersistentPageCacheManifest(Map<String, Instant> fetchTimes, boolean validated) {
		this.fetchTimes = new HashMap<>(fetchTimes);
		if (validated) {
			// pages fetched one after another are mostly read one after another in the next run too, so few requests are for pages not needed
			List<String> titles = fetchTimes.entrySet().stream()
					.sorted(Map.Entry.<String, Instant>comparingByValue().thenComparing(Map.Entry.comparingByKey(Comparator.naturalOrder())))
					.map(Map.Entry::getKey)
					.toList();
			Lists.partition(titles, PersistentPageCacheValidator.TITLES_PER_REQUEST)
					.forEach(group -> group.forEach(title -> groups.put(title, group)));
		}
	}

	boolean contains(String title) {
		return fetchTimes.containsKey(title);
	}

	void put(String title, Instant fetchTime) {
		fetchTimes.put(title, fetchTime);
		groups.remove(title);
	}

	void remove(String title) {
		fetchTimes.remove(title);
		groups.remove(title);
	}

	/**
	 * @return fetch times of the page and of others to validate with it; empty when the page was already validated
	 */
	Map<String, Instant> findNotValidated(String title) {
		return groups.getOrDefault(title, List.of()).stream()
				.filter(groups::containsKey)
				.collect(Collectors.toMap(Function.identity(), fetchTimes::get));
	}

	void markValidated(Set<String> titles) {
		groups.keySet().removeAll(titles);
	}

	Map<String, Instant> getFetchTimes() {
		return Collections.unmodifiableMap(fetchTimes);
	}

}
