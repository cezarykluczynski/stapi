package com.cezarykluczynski.stapi.etl.mediawiki.cache.persistent;

import com.cezarykluczynski.stapi.etl.common.service.step.StepLogger;
import com.cezarykluczynski.stapi.etl.mediawiki.api.enums.MediaWikiSource;
import com.cezarykluczynski.stapi.etl.mediawiki.statistics.PageFetchEvent;
import com.cezarykluczynski.stapi.etl.mediawiki.statistics.PageFetchStatistics;
import com.cezarykluczynski.stapi.util.exception.StapiRuntimeException;
import com.google.common.collect.Maps;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.batch.core.step.StepExecution;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.EnumMap;
import java.util.Map;
import java.util.Set;

/**
 * Keeps action=parse responses between ETL runs, so pages that did not change since they were fetched are not fetched again.
 * Not to be confused with the in-run caches (pagesCache, PageCacheStorage), which only live for a single run. On first use for
 * a source in a run, every cached page of that source is validated against the wiki (see PersistentPageCacheValidator); after
 * that, the validated manifest is kept in memory for the rest of the run.
 */
@Slf4j
@Service
public class PersistentPageCache implements StepLogger {

	private static final int SAVE_MANIFEST_EVERY_STORES = 500;

	private final PersistentPageCacheProperties persistentPageCacheProperties;

	private final PersistentPageCacheStore persistentPageCacheStore;

	private final PersistentPageCacheValidator persistentPageCacheValidator;

	private final PageFetchStatistics pageFetchStatistics;

	private final Map<MediaWikiSource, Map<String, Instant>> manifests = new EnumMap<>(MediaWikiSource.class);

	private int storesSinceManifestSave;

	@SuppressFBWarnings("EI_EXPOSE_REP2")
	public PersistentPageCache(PersistentPageCacheProperties persistentPageCacheProperties, PersistentPageCacheStore persistentPageCacheStore,
			PersistentPageCacheValidator persistentPageCacheValidator, PageFetchStatistics pageFetchStatistics) {
		boolean filesystemStore = PersistentPageCacheProperties.STORE_FILESYSTEM.equals(persistentPageCacheProperties.getStore());
		if (persistentPageCacheProperties.isEnabled() && filesystemStore && StringUtils.isBlank(persistentPageCacheProperties.getDirectory())) {
			throw new StapiRuntimeException("Property etl.persistent-page-cache.directory is required when the persistent page cache is enabled "
					+ "with the filesystem store");
		}
		this.persistentPageCacheProperties = persistentPageCacheProperties;
		this.persistentPageCacheStore = persistentPageCacheStore;
		this.persistentPageCacheValidator = persistentPageCacheValidator;
		this.pageFetchStatistics = pageFetchStatistics;
	}

	/**
	 * @return page body, or null when the cache is disabled or holds no valid copy of the page
	 */
	public synchronized String get(String title, MediaWikiSource mediaWikiSource) {
		if (!persistentPageCacheProperties.isEnabled()) {
			return null;
		}
		String key = toKey(title);
		Map<String, Instant> manifest = validatedManifest(mediaWikiSource);
		if (!manifest.containsKey(key)) {
			pageFetchStatistics.record(PageFetchEvent.PERSISTENT_CACHE_MISS);
			return null;
		}
		String pageBody = persistentPageCacheStore.loadPage(mediaWikiSource, key);
		if (pageBody == null) {
			manifest.remove(key);
			pageFetchStatistics.record(PageFetchEvent.PERSISTENT_CACHE_MISS);
			return null;
		}
		pageFetchStatistics.record(PageFetchEvent.PERSISTENT_CACHE_HIT);
		return pageBody;
	}

	/**
	 * @param fetchStart when the fetch of this page body started; a page touched after it will be fetched again next run
	 */
	public synchronized void put(String title, MediaWikiSource mediaWikiSource, String pageBody, Instant fetchStart) {
		if (!persistentPageCacheProperties.isEnabled() || !isPage(pageBody)) {
			return;
		}
		String key = toKey(title);
		persistentPageCacheStore.savePage(mediaWikiSource, key, pageBody);
		validatedManifest(mediaWikiSource).put(key, fetchStart);
		pageFetchStatistics.record(PageFetchEvent.PERSISTENT_CACHE_STORE);
		storesSinceManifestSave++;
		if (storesSinceManifestSave >= SAVE_MANIFEST_EVERY_STORES) {
			saveManifests();
		}
	}

	@PreDestroy
	public synchronized void saveManifests() {
		manifests.forEach(persistentPageCacheStore::saveManifest);
		storesSinceManifestSave = 0;
	}

	@Override
	public void stepStarted(StepExecution stepExecution) {
		// do nothing
	}

	@Override
	public void stepEnded(StepExecution stepExecution) {
		saveManifests();
	}

	private Map<String, Instant> validatedManifest(MediaWikiSource mediaWikiSource) {
		Map<String, Instant> manifest = manifests.get(mediaWikiSource);
		if (manifest == null) {
			// first use of this source in this run: the only time its manifest is read and validated
			manifest = loadAndValidate(mediaWikiSource);
			manifests.put(mediaWikiSource, manifest);
		}
		return manifest;
	}

	private Map<String, Instant> loadAndValidate(MediaWikiSource mediaWikiSource) {
		Map<String, Instant> manifest = Maps.newHashMap(persistentPageCacheStore.loadManifest(mediaWikiSource));
		if (manifest.isEmpty()) {
			log.info("Persistent page cache for {} is empty", mediaWikiSource);
			return manifest;
		}
		if (!persistentPageCacheProperties.isValidated()) {
			log.info("Using {} pages in persistent page cache for {} without validation", manifest.size(), mediaWikiSource);
			return manifest;
		}
		log.info("Validating {} pages in persistent page cache for {}", manifest.size(), mediaWikiSource);
		Set<String> stale = persistentPageCacheValidator.findStale(mediaWikiSource, manifest);
		for (String title : stale) {
			manifest.remove(title);
			persistentPageCacheStore.deletePage(mediaWikiSource, title);
		}
		persistentPageCacheStore.saveManifest(mediaWikiSource, manifest);
		log.info("Persistent page cache for {}: {} pages valid, {} changed or deleted since fetched", mediaWikiSource, manifest.size(),
				stale.size());
		return manifest;
	}

	private static String toKey(String title) {
		return StringUtils.substringBefore(title, "#");
	}

	// error responses (e.g. missing page) are not kept, so they are retried next run
	private static boolean isPage(String pageBody) {
		return pageBody != null && pageBody.contains("<parse ") && !pageBody.contains("<error ");
	}

}
