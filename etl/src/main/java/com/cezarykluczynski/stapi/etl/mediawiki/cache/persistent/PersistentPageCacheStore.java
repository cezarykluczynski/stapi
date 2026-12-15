package com.cezarykluczynski.stapi.etl.mediawiki.cache.persistent;

import com.cezarykluczynski.stapi.etl.mediawiki.api.enums.MediaWikiSource;

import java.time.Instant;
import java.util.Map;

/**
 * Storage for the persistent page cache. The manifest maps each cached page title to the moment its fetch started.
 */
public interface PersistentPageCacheStore {

	Map<String, Instant> loadManifest(MediaWikiSource mediaWikiSource);

	void saveManifest(MediaWikiSource mediaWikiSource, Map<String, Instant> fetchTimes);

	/**
	 * @return page body, or null when the page is not stored or cannot be read
	 */
	String loadPage(MediaWikiSource mediaWikiSource, String title);

	void savePage(MediaWikiSource mediaWikiSource, String title, String pageBody);

	void deletePage(MediaWikiSource mediaWikiSource, String title);

}
