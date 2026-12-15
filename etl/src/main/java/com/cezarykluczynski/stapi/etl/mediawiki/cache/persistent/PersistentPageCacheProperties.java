package com.cezarykluczynski.stapi.etl.mediawiki.cache.persistent;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Data
@ConfigurationProperties(prefix = "etl.persistent-page-cache")
public class PersistentPageCacheProperties {

	/**
	 * Whether wiki pages are kept between ETL runs, so pages that did not change since are not fetched again.
	 */
	private boolean enabled;

	/**
	 * Where the pages are kept. Required when enabled.
	 */
	private String directory;

}
