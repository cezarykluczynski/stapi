package com.cezarykluczynski.stapi.etl.common.checkpoint;

import com.google.common.base.Stopwatch;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.Strings;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.core.sync.ResponseTransformer;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.ListObjectsV2Request;
import software.amazon.awssdk.services.s3.model.ListObjectsV2Response;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Object;

import java.io.File;
import java.nio.file.Path;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Slf4j
@Service
@RequiredArgsConstructor
@ConditionalOnProperty(value = "etl.checkpoint.s3.enabled", havingValue = "true")
public class S3CheckpointStore {

	private static final String FILE_NAME_TEMPLATE = "step_%s_%s.%s";
	private static final String CHECKPOINT_EXTENSION = "sql";
	private static final String REPORT_EXTENSION = "json";
	private static final String SEPARATOR = "/";
	private static final String PAD_CHAR = "0";
	private static final int PAD_LENGTH = 2;
	private static final Pattern FILE_NAME_PATTERN = Pattern.compile("step_(\\d+)_[A-Z0-9_]+\\.sql");

	private final S3Client s3Client;
	private final CheckpointProperties checkpointProperties;
	private final CheckpointS3Properties checkpointS3Properties;

	public boolean upload(File backupFile, Integer stepOrder, String stepName) {
		String key = createKey(stepOrder, stepName, CHECKPOINT_EXTENSION);
		Stopwatch stopwatch = Stopwatch.createStarted();
		try {
			PutObjectRequest putObjectRequest = PutObjectRequest.builder()
					.bucket(checkpointS3Properties.getBucket())
					.key(key)
					.build();
			s3Client.putObject(putObjectRequest, RequestBody.fromFile(backupFile));
		} catch (SdkException e) {
			log.error("Failed to upload checkpoint for step {} to S3 key {}.", stepName, key, e);
			return false;
		}
		log.info("Checkpoint for step {} uploaded to S3 key {} in {} seconds.", stepName, key, stopwatch.elapsed(TimeUnit.SECONDS));
		return true;
	}

	/**
	 * Uploads the JSON report of the step next to its checkpoint. A failed step has a report, but no checkpoint.
	 */
	public boolean uploadReport(byte[] report, Integer stepOrder, String stepName) {
		String key = createKey(stepOrder, stepName, REPORT_EXTENSION);
		try {
			s3Client.putObject(PutObjectRequest.builder()
					.bucket(checkpointS3Properties.getBucket())
					.key(key)
					.contentType("application/json")
					.build(), RequestBody.fromBytes(report));
		} catch (SdkException e) {
			log.error("Failed to upload report for step {} to S3 key {}.", stepName, key, e);
			return false;
		}
		log.info("Report for step {} uploaded to S3 key {}.", stepName, key);
		return true;
	}

	/**
	 * @return key of the checkpoint of the run with the highest step number, if the run has any
	 */
	public Optional<String> findLatestKey() {
		String runPrefix = createRunPrefix();
		ListObjectsV2Request.Builder listObjectsV2RequestBuilder = ListObjectsV2Request.builder()
				.bucket(checkpointS3Properties.getBucket())
				.prefix(runPrefix);
		String latestKey = null;
		int latestStepOrder = -1;
		ListObjectsV2Response listObjectsV2Response;
		do {
			listObjectsV2Response = s3Client.listObjectsV2(listObjectsV2RequestBuilder.build());
			for (S3Object s3Object : listObjectsV2Response.contents()) {
				Matcher matcher = FILE_NAME_PATTERN.matcher(Strings.CS.removeStart(s3Object.key(), runPrefix));
				if (matcher.matches() && Integer.parseInt(matcher.group(1)) > latestStepOrder) {
					latestStepOrder = Integer.parseInt(matcher.group(1));
					latestKey = s3Object.key();
				}
			}
			listObjectsV2RequestBuilder.continuationToken(listObjectsV2Response.nextContinuationToken());
		} while (Boolean.TRUE.equals(listObjectsV2Response.isTruncated()));
		return Optional.ofNullable(latestKey);
	}

	/**
	 * Downloads the checkpoint to the given file, which must not exist yet.
	 */
	public void download(String key, Path targetFile) {
		Stopwatch stopwatch = Stopwatch.createStarted();
		GetObjectRequest getObjectRequest = GetObjectRequest.builder()
				.bucket(checkpointS3Properties.getBucket())
				.key(key)
				.build();
		s3Client.getObject(getObjectRequest, ResponseTransformer.toFile(targetFile));
		log.info("Checkpoint {} downloaded from S3 in {} seconds.", key, stopwatch.elapsed(TimeUnit.SECONDS));
	}

	/**
	 * Uploads any other file of the current run.
	 */
	public void uploadFile(String name, byte[] content) {
		s3Client.putObject(PutObjectRequest.builder()
				.bucket(checkpointS3Properties.getBucket())
				.key(createRunPrefix() + name)
				.build(), RequestBody.fromBytes(content));
	}

	/**
	 * @return content of a file that was uploaded in the given run, if it exists
	 */
	public Optional<byte[]> downloadFile(String runId, String name) {
		try {
			return Optional.of(s3Client.getObjectAsBytes(GetObjectRequest.builder()
					.bucket(checkpointS3Properties.getBucket())
					.key(createRunPrefix(runId) + name)
					.build()).asByteArray());
		} catch (NoSuchKeyException e) {
			return Optional.empty();
		}
	}

	private String createKey(Integer stepOrder, String stepName, String extension) {
		String fileName = String.format(FILE_NAME_TEMPLATE, StringUtils.leftPad(String.valueOf(stepOrder), PAD_LENGTH, PAD_CHAR), stepName,
				extension);
		return createRunPrefix() + fileName;
	}

	private String createRunPrefix() {
		return createRunPrefix(checkpointProperties.getRunId());
	}

	private String createRunPrefix(String runId) {
		return Stream.of(checkpointS3Properties.getPrefix(), runId)
				.filter(StringUtils::isNotBlank)
				.map(part -> Strings.CS.removeEnd(Strings.CS.removeStart(part, SEPARATOR), SEPARATOR))
				.collect(Collectors.joining(SEPARATOR)) + SEPARATOR;
	}

}
