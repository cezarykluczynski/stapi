package com.cezarykluczynski.stapi.etl.common.checkpoint;

import com.cezarykluczynski.stapi.etl.common.aws.S3ClientFactory;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.services.s3.S3Client;

import java.time.YearMonth;

@Slf4j
@Configuration
@EnableConfigurationProperties({CheckpointProperties.class, CheckpointS3Properties.class, CheckpointRestoreProperties.class})
public class CheckpointConfiguration {

	@Bean
	@ConditionalOnProperty(value = "etl.checkpoint.s3.enabled", havingValue = "true")
	public S3Client checkpointS3Client(CheckpointProperties checkpointProperties, CheckpointS3Properties checkpointS3Properties,
			S3ClientFactory s3ClientFactory) {
		if (StringUtils.isBlank(checkpointS3Properties.getBucket())) {
			throw new IllegalStateException("Checkpoints in S3 need etl.checkpoint.s3.bucket to be set.");
		}
		if (StringUtils.isBlank(checkpointProperties.getRunId())) {
			checkpointProperties.setRunId(YearMonth.now().toString());
			log.info("No etl.checkpoint.run-id set, using the current month {} as run id.", checkpointProperties.getRunId());
		}
		return s3ClientFactory.create("checkpoints in S3", checkpointS3Properties.getRegion(), checkpointS3Properties.getProfile());
	}

}
