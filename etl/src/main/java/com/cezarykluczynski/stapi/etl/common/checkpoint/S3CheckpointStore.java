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
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import java.io.File;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Slf4j
@Service
@RequiredArgsConstructor
@ConditionalOnProperty(value = "etl.checkpoint.s3.enabled", havingValue = "true")
public class S3CheckpointStore {

	private static final String FILE_NAME_TEMPLATE = "step_%s_%s.sql";
	private static final String SEPARATOR = "/";
	private static final String PAD_CHAR = "0";
	private static final int PAD_LENGTH = 2;

	private final S3Client s3Client;
	private final CheckpointProperties checkpointProperties;
	private final CheckpointS3Properties checkpointS3Properties;

	public boolean upload(File backupFile, Integer stepOrder, String stepName) {
		String key = createKey(stepOrder, stepName);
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

	private String createKey(Integer stepOrder, String stepName) {
		String fileName = String.format(FILE_NAME_TEMPLATE, StringUtils.leftPad(String.valueOf(stepOrder), PAD_LENGTH, PAD_CHAR), stepName);
		return Stream.of(checkpointS3Properties.getPrefix(), checkpointProperties.getRunId(), fileName)
				.filter(StringUtils::isNotBlank)
				.map(part -> Strings.CS.removeEnd(Strings.CS.removeStart(part, SEPARATOR), SEPARATOR))
				.collect(Collectors.joining(SEPARATOR));
	}

}
