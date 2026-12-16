package com.cezarykluczynski.stapi.etl.common.checkpoint;

import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.auth.credentials.ProfileCredentialsProvider;
import software.amazon.awssdk.core.exception.SdkClientException;
import software.amazon.awssdk.http.urlconnection.UrlConnectionHttpClient;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.regions.providers.DefaultAwsRegionProviderChain;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3ClientBuilder;

import java.time.YearMonth;

@Slf4j
@Configuration
@EnableConfigurationProperties({CheckpointProperties.class, CheckpointS3Properties.class, CheckpointRestoreProperties.class})
public class CheckpointConfiguration {

	/**
	 * Credentials come from the profile in etl.checkpoint.s3.profile when set (local runs), otherwise from the AWS default
	 * chain (the task role on Fargate).
	 */
	@Bean
	@ConditionalOnProperty(value = "etl.checkpoint.s3.enabled", havingValue = "true")
	public S3Client checkpointS3Client(CheckpointProperties checkpointProperties, CheckpointS3Properties checkpointS3Properties) {
		if (StringUtils.isBlank(checkpointS3Properties.getBucket())) {
			throw new IllegalStateException("Checkpoints in S3 need etl.checkpoint.s3.bucket to be set.");
		}
		if (StringUtils.isBlank(checkpointProperties.getRunId())) {
			checkpointProperties.setRunId(YearMonth.now().toString());
			log.info("No etl.checkpoint.run-id set, using the current month {} as run id.", checkpointProperties.getRunId());
		}
		S3ClientBuilder s3ClientBuilder = S3Client.builder()
				.httpClient(UrlConnectionHttpClient.create());
		String profile = checkpointS3Properties.getProfile();
		if (StringUtils.isNotBlank(profile)) {
			log.info("Checkpoints in S3 use credentials from AWS profile {}.", profile);
			s3ClientBuilder.credentialsProvider(ProfileCredentialsProvider.create(profile));
		} else {
			log.info("Checkpoints in S3 use credentials from the AWS default chain, as no profile is set in STAPI_AWS_PROFILE.");
		}
		return s3ClientBuilder
				.region(resolveRegion(checkpointS3Properties.getRegion(), profile))
				.build();
	}

	private static Region resolveRegion(String region, String profile) {
		if (StringUtils.isNotBlank(region)) {
			return Region.of(region);
		}
		DefaultAwsRegionProviderChain.Builder regionProviderChainBuilder = DefaultAwsRegionProviderChain.builder();
		if (StringUtils.isNotBlank(profile)) {
			regionProviderChainBuilder.profileName(profile);
		}
		try {
			return regionProviderChainBuilder.build().getRegion();
		} catch (SdkClientException e) {
			throw new IllegalStateException(String.format("No AWS region found for checkpoints in S3 (profile: %s). Set etl.checkpoint.s3.region, "
					+ "or STAPI_AWS_PROFILE to a profile that has a region.", StringUtils.defaultIfBlank(profile, "none")), e);
		}
	}

}
