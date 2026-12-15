package com.cezarykluczynski.stapi.etl.mediawiki.api;

import com.cezarykluczynski.stapi.etl.mediawiki.api.enums.MediaWikiSource;
import com.cezarykluczynski.stapi.etl.mediawiki.cache.persistent.PersistentPageCache;
import com.cezarykluczynski.stapi.etl.mediawiki.connector.bliki.BlikiConnector;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Instant;

/**
 * Provides raw API responses for single pages: from the persistent page cache when it holds a valid copy, otherwise from the wiki.
 */
@Service
@RequiredArgsConstructor
public class PageBodyProvider {

	private final BlikiConnector blikiConnector;

	private final PersistentPageCache persistentPageCache;

	public String getPage(String title, MediaWikiSource mediaWikiSource) {
		String cachedPageBody = persistentPageCache.get(title, mediaWikiSource);
		if (cachedPageBody != null) {
			return cachedPageBody;
		}
		Instant fetchStart = Instant.now();
		String pageBody = blikiConnector.getPage(title, mediaWikiSource);
		persistentPageCache.put(title, mediaWikiSource, pageBody, fetchStart);
		return pageBody;
	}

	public String getPageInfo(String title, MediaWikiSource mediaWikiSource) {
		return blikiConnector.getPageInfo(title, mediaWikiSource);
	}

}
