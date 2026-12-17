package com.cezarykluczynski.stapi.etl.mediawiki.cache.persistent;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Data
@ConfigurationProperties(prefix = "etl.persistent-page-cache.s3")
public class PersistentPageCacheS3Properties {

	/**
	 * Required when etl.persistent-page-cache.store is s3.
	 */
	private String bucket;

	/**
	 * Key prefix, like page-cache; pages are stored under {@code <prefix>/<source>/}.
	 */
	private String prefix;

	/**
	 * Optional; when empty, the region of the profile, or of the AWS default region chain.
	 */
	private String region;

	/**
	 * Optional AWS profile for local runs (environment variable STAPI_AWS_PROFILE); when empty, the AWS default credential
	 * chain is used, which on Fargate is the task role.
	 */
	private String profile;

}
