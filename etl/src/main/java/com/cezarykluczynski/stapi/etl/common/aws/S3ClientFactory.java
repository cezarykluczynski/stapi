package com.cezarykluczynski.stapi.etl.common.aws;

import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.auth.credentials.ProfileCredentialsProvider;
import software.amazon.awssdk.core.exception.SdkClientException;
import software.amazon.awssdk.http.urlconnection.UrlConnectionHttpClient;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.regions.providers.DefaultAwsRegionProviderChain;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3ClientBuilder;

/**
 * Builds S3 clients for the ETL features that use S3. Credentials come from the given AWS profile when set (local runs, usually
 * from the environment variable STAPI_AWS_PROFILE), otherwise from the AWS default chain (the task role on Fargate).
 */
@Slf4j
@Service
public class S3ClientFactory {

	/**
	 * @param purpose what the client is for, used in logs and errors, like "checkpoints in S3"
	 * @param region optional; when empty, the region of the profile, or of the AWS default region chain
	 * @param profile optional AWS profile
	 */
	public S3Client create(String purpose, String region, String profile) {
		S3ClientBuilder s3ClientBuilder = S3Client.builder()
				.httpClient(UrlConnectionHttpClient.create());
		if (StringUtils.isNotBlank(profile)) {
			log.info("{} use credentials from AWS profile {}.", StringUtils.capitalize(purpose), profile);
			s3ClientBuilder.credentialsProvider(ProfileCredentialsProvider.create(profile));
		} else {
			log.info("{} use credentials from the AWS default chain, as no profile is set in STAPI_AWS_PROFILE.", StringUtils.capitalize(purpose));
		}
		return s3ClientBuilder
				.region(resolveRegion(purpose, region, profile))
				.build();
	}

	private static Region resolveRegion(String purpose, String region, String profile) {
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
			throw new IllegalStateException(String.format("No AWS region found for %s (profile: %s). Set the region property, "
					+ "or STAPI_AWS_PROFILE to a profile that has a region.", purpose, StringUtils.defaultIfBlank(profile, "none")), e);
		}
	}

}
