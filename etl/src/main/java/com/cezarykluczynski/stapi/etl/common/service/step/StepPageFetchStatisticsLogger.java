package com.cezarykluczynski.stapi.etl.common.service.step;

import com.cezarykluczynski.stapi.etl.mediawiki.statistics.PageFetchEvent;
import com.cezarykluczynski.stapi.etl.mediawiki.statistics.PageFetchStatistics;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.batch.core.step.StepExecution;
import org.springframework.stereotype.Service;

import java.time.Duration;

@Slf4j
@Service
@RequiredArgsConstructor
public class StepPageFetchStatisticsLogger implements StepLogger {

	private static final int PERCENT = 100;

	private final PageFetchStatistics pageFetchStatistics;

	@Override
	public void stepStarted(StepExecution stepExecution) {
		pageFetchStatistics.reset();
	}

	@Override
	public void stepEnded(StepExecution stepExecution) {
		String stepName = stepExecution.getStepName();
		long pageRequests = pageFetchStatistics.get(PageFetchEvent.PAGE_REQUESTED);
		long primaryPageRequests = pageFetchStatistics.get(PageFetchEvent.PRIMARY_PAGE_REQUESTED);
		long redirectsFollowed = pageFetchStatistics.get(PageFetchEvent.REDIRECT_FOLLOWED);
		long parseRequests = pageFetchStatistics.get(PageFetchEvent.PARSE_REQUEST);
		long pageInfoRequests = pageFetchStatistics.get(PageFetchEvent.PAGE_INFO_REQUEST);
		long wikiRequests = pageFetchStatistics.get(PageFetchEvent.WIKI_REQUEST);
		long persistentCacheHits = pageFetchStatistics.get(PageFetchEvent.PERSISTENT_CACHE_HIT);
		long persistentCacheStores = pageFetchStatistics.get(PageFetchEvent.PERSISTENT_CACHE_STORE);
		// every page body comes from exactly one of: a parse request, the persistent cache, or the in-run caches
		long inRunCacheHits = Math.max(0, pageRequests + redirectsFollowed - parseRequests - persistentCacheHits);
		long wikiMillis = pageFetchStatistics.getWikiMillis();
		long stepMillis = stepExecution.getStartTime() == null || stepExecution.getLastUpdated() == null ? 0
				: Duration.between(stepExecution.getStartTime(), stepExecution.getLastUpdated()).toMillis();

		log.info("Step {} page fetches: {} getPage calls ({} primary, {} secondary), {} redirects followed; page bodies from "
						+ "{} parse requests, {} persistent cache hits, {} in-run cache hits; {} stored in persistent cache. "
						+ "Wiki requests: {} ({} parse, {} page info, {} other), {} s of {} s step time ({}%) spent on them.",
				stepName, pageRequests, primaryPageRequests, pageRequests - primaryPageRequests, redirectsFollowed,
				parseRequests, persistentCacheHits, inRunCacheHits, persistentCacheStores, wikiRequests, parseRequests,
				pageInfoRequests, wikiRequests - parseRequests - pageInfoRequests, wikiMillis / 1000, stepMillis / 1000,
				stepMillis == 0 ? 0 : wikiMillis * PERCENT / stepMillis);
		logPersistentPageCache(stepName, persistentCacheHits, persistentCacheStores);
	}

	private void logPersistentPageCache(String stepName, long persistentCacheHits, long persistentCacheStores) {
		long persistentCacheMisses = pageFetchStatistics.get(PageFetchEvent.PERSISTENT_CACHE_MISS);
		long persistentCacheStale = pageFetchStatistics.get(PageFetchEvent.PERSISTENT_CACHE_STALE);
		long storeReadHits = pageFetchStatistics.get(PageFetchEvent.PERSISTENT_STORE_READ_HIT);
		long storeReadMisses = pageFetchStatistics.get(PageFetchEvent.PERSISTENT_STORE_READ_MISS);
		long storeReadFailures = pageFetchStatistics.get(PageFetchEvent.PERSISTENT_STORE_READ_FAILURE);
		long storeWriteFailures = pageFetchStatistics.get(PageFetchEvent.PERSISTENT_STORE_WRITE_FAILURE);
		long storeDeleteFailures = pageFetchStatistics.get(PageFetchEvent.PERSISTENT_STORE_DELETE_FAILURE);
		if (persistentCacheHits + persistentCacheMisses + persistentCacheStores + storeReadFailures + storeWriteFailures
				+ storeDeleteFailures == 0) {
			// persistent page cache disabled, or not used by this step
			return;
		}
		log.info("Step {} persistent page cache: {} hits, {} misses, {} changed since, {} stored; storage: {} reads, "
						+ "{} files not found, {} read failures, {} write failures, {} delete failures.",
				stepName, persistentCacheHits, persistentCacheMisses, persistentCacheStale, persistentCacheStores,
				storeReadHits, storeReadMisses, storeReadFailures, storeWriteFailures, storeDeleteFailures);
	}

}
