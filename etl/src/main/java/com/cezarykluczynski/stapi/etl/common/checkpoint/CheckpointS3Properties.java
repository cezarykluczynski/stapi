package com.cezarykluczynski.stapi.etl.common.checkpoint;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Data
@ConfigurationProperties(prefix = "etl.checkpoint.s3")
public class CheckpointS3Properties {

	/**
	 * Uploads the database dump made after each step to S3, so that a run can be resumed elsewhere.
	 */
	private boolean enabled;

	private String bucket;

	/**
	 * Key prefix; checkpoints are stored as {@code <prefix>/<run-id>/step_<order>_<step name>.sql}.
	 */
	private String prefix;

	/**
	 * Optional; when empty, the region is taken from the profile, or from the AWS default region chain.
	 */
	private String region;

	/**
	 * Optional AWS profile for local runs (environment variable STAPI_AWS_PROFILE); when empty, the AWS default credential
	 * chain is used, which on Fargate is the task role.
	 */
	private String profile;

}
