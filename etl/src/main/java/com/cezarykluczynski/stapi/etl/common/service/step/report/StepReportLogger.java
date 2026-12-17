package com.cezarykluczynski.stapi.etl.common.service.step.report;

import com.cezarykluczynski.stapi.etl.common.checkpoint.S3CheckpointStore;
import com.cezarykluczynski.stapi.etl.common.service.step.StepLogger;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.batch.core.step.StepExecution;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Writes a JSON report (see {@link StepReport}) after each step, also after a failed one, in addition to what other loggers log.
 * A report that cannot be written is logged, and never stops the ETL.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class StepReportLogger implements StepLogger, InitializingBean {

	private final StepReportProperties stepReportProperties;
	private final StepReportFactory stepReportFactory;
	private final ObjectMapper objectMapper;
	private final ObjectProvider<S3CheckpointStore> s3CheckpointStoreProvider;

	@Override
	public void afterPropertiesSet() {
		if (stepReportProperties.isEnabled() && StringUtils.isBlank(stepReportProperties.getDirectory())
				&& s3CheckpointStoreProvider.getIfAvailable() == null) {
			throw new IllegalStateException("Step reports need etl.step-report.directory to be set, or etl.checkpoint.s3.enabled.");
		}
	}

	@Override
	public void stepStarted(StepExecution stepExecution) {
		// do nothing
	}

	@Override
	public void stepEnded(StepExecution stepExecution) {
		if (!stepReportProperties.isEnabled()) {
			return;
		}
		StepReport stepReport = stepReportFactory.create(stepExecution);
		byte[] content = objectMapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(stepReport);
		if (StringUtils.isNotBlank(stepReportProperties.getDirectory())) {
			writeToDirectory(stepReport, content);
		}
		S3CheckpointStore s3CheckpointStore = s3CheckpointStoreProvider.getIfAvailable();
		if (s3CheckpointStore != null) {
			s3CheckpointStore.uploadReport(content, stepReport.stepOrder(), stepReport.stepName());
		}
	}

	private void writeToDirectory(StepReport stepReport, byte[] content) {
		Path directory = Path.of(stepReportProperties.getDirectory());
		Path file = directory.resolve(String.format("step_%02d_%s.json", stepReport.stepOrder(), stepReport.stepName()));
		try {
			Files.createDirectories(directory);
			Files.write(file, content);
			log.info("Report for step {} written to {}.", stepReport.stepName(), file);
		} catch (IOException e) {
			log.error("Failed to write report for step {} to {}.", stepReport.stepName(), file, e);
		}
	}

}
