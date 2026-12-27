package com.cezarykluczynski.stapi.etl.mediawiki.cache.persistent;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Data
@ConfigurationProperties(prefix = "etl.persistent-page-cache")
public class PersistentPageCacheProperties {

	public static final String STORE_FILESYSTEM = "filesystem";
	public static final String STORE_S3 = "s3";

	/**
	 * Whether wiki pages are kept between ETL runs, so pages that did not change since are not fetched again.
	 */
	private boolean enabled;

	/**
	 * Where the pages are kept: filesystem (in directory), or s3 (etl.persistent-page-cache.s3.*).
	 */
	private String store = STORE_FILESYSTEM;

	/**
	 * Directory the pages are kept in. Required when enabled with the filesystem store.
	 */
	private String directory;

	/**
	 * Whether pages that changed on the wiki since they were fetched are fetched again. Turned off to run a step again with the same pages.
	 */
	private boolean validated = true;

}
