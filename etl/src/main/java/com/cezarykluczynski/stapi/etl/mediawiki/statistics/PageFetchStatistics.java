package com.cezarykluczynski.stapi.etl.mediawiki.statistics;

import org.springframework.stereotype.Service;

import java.util.EnumMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

@Service
public class PageFetchStatistics {

	private final Map<PageFetchEvent, AtomicLong> counters = new EnumMap<>(PageFetchEvent.class);

	private final AtomicLong wikiMillis = new AtomicLong();

	public PageFetchStatistics() {
		for (PageFetchEvent pageFetchEvent : PageFetchEvent.values()) {
			counters.put(pageFetchEvent, new AtomicLong());
		}
	}

	public void record(PageFetchEvent pageFetchEvent) {
		counters.get(pageFetchEvent).incrementAndGet();
	}

	/**
	 * Time spent on wiki requests, including the wait for the minimal interval between them.
	 */
	public void addWikiMillis(long millis) {
		wikiMillis.addAndGet(millis);
	}

	public long get(PageFetchEvent pageFetchEvent) {
		return counters.get(pageFetchEvent).get();
	}

	public long getWikiMillis() {
		return wikiMillis.get();
	}

	public void reset() {
		counters.values().forEach(counter -> counter.set(0));
		wikiMillis.set(0);
	}

}
