package com.cezarykluczynski.stapi.etl.genderize.store;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Data
@ConfigurationProperties(prefix = "source.genderize.answers.s3")
public class GenderizeAnswersS3Properties {

	/**
	 * Whether answers from genderize.io are kept in S3 between ETL runs, so the same names do not use up the quota again.
	 */
	private boolean enabled;

	private String bucket;

	/**
	 * Key of the JSON object with all the answers.
	 */
	private String key;

	/**
	 * Optional; when empty, the region of the profile, or of the AWS default region chain.
	 */
	private String region;

	/**
	 * Optional AWS profile for local runs; when empty, the AWS default credential chain is used, which on Fargate is the task role.
	 */
	private String profile;

}
