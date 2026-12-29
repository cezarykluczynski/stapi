package com.cezarykluczynski.stapi.etl.mediawiki.statistics;

public enum PageFetchEvent {

	/** PageApi.getPage called, for the page a step reads or for any page a processor looks up. */
	PAGE_REQUESTED,

	/** PageApi.getPage called for the page a step reads (PageHeaderProcessor). */
	PRIMARY_PAGE_REQUESTED,

	REDIRECT_FOLLOWED,

	/** action=parse request sent to a wiki. */
	PARSE_REQUEST,

	/** action=query request for a single page's info sent to a wiki. */
	PAGE_INFO_REQUEST,

	/** Any request sent to a wiki: pages, page info, categories, transclusions, persistent cache validation. */
	WIKI_REQUEST,

	/** Page served from the persistent page cache. */
	PERSISTENT_CACHE_HIT,

	/** Page not in the persistent page cache (never fetched, changed since, or its file was lost), so it is fetched. */
	PERSISTENT_CACHE_MISS,

	/** Page removed from the persistent page cache, because it changed or was deleted since; not always one that the step needs. */
	PERSISTENT_CACHE_STALE,

	/** Fetched page stored in the persistent page cache. */
	PERSISTENT_CACHE_STORE,

	/** Persistent page cache storage: page file found and read. */
	PERSISTENT_STORE_READ_HIT,

	/** Persistent page cache storage: page file not found. */
	PERSISTENT_STORE_READ_MISS,

	/** Persistent page cache storage: page or manifest file found, but could not be read. */
	PERSISTENT_STORE_READ_FAILURE,

	/** Persistent page cache storage: page or manifest file could not be written. */
	PERSISTENT_STORE_WRITE_FAILURE,

	/** Persistent page cache storage: page file could not be deleted. */
	PERSISTENT_STORE_DELETE_FAILURE

}
