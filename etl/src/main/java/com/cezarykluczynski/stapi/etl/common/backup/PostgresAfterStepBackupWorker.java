package com.cezarykluczynski.stapi.etl.common.backup;

import com.cezarykluczynski.stapi.etl.common.checkpoint.S3CheckpointStore;
import com.cezarykluczynski.stapi.etl.configuration.job.properties.StepProperties;
import com.google.common.base.Stopwatch;
import lombok.RequiredArgsConstructor;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import org.springframework.batch.core.step.StepExecution;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import java.io.File;
import java.util.Optional;
import java.util.concurrent.TimeUnit;

@Slf4j
@Service
@RequiredArgsConstructor
public class PostgresAfterStepBackupWorker implements AfterStepBackupWorker {

	private final BackupFileUtils backupFileUtils;
	private final PostgresCommandProvider postgresCommandProvider;
	private final ObjectProvider<S3CheckpointStore> s3CheckpointStoreProvider;

	@Override
	public boolean supports(String driveClassName) {
		return "org.postgresql.Driver".equals(driveClassName);
	}

	@Override
	public boolean backupStep(StepExecution stepExecution, StepProperties stepProperties) {
		Optional<File> backupFileOptional = dump(stepExecution, stepProperties);
		if (backupFileOptional.isEmpty()) {
			return false;
		}
		S3CheckpointStore s3CheckpointStore = s3CheckpointStoreProvider.getIfAvailable();
		if (s3CheckpointStore == null) {
			return true;
		}
		File backupFile = backupFileOptional.get();
		if (!s3CheckpointStore.upload(backupFile, stepProperties.getOrder(), stepExecution.getStepName())) {
			return false;
		}
		if (!backupFileUtils.keepsBackupFiles()) {
			backupFileUtils.delete(backupFile);
		}
		return true;
	}

	@SneakyThrows
	@SuppressWarnings("ReturnCount")
	private Optional<File> dump(StepExecution stepExecution, StepProperties stepProperties) {
		@SuppressWarnings("VariableDeclarationUsageDistance")
		Stopwatch stopwatch = Stopwatch.createStarted();
		if (!backupFileUtils.validateSourceDirectoryExistence()) {
			return Optional.empty();
		}

		String stepName = stepExecution.getStepName();
		Optional<File> backupFileOptional = backupFileUtils.createBackupFile(stepExecution, stepProperties);
		if (backupFileOptional.isEmpty()) {
			return Optional.empty();
		}

		File backupFile = backupFileOptional.get();
		Optional<PostgresCommand> commandOptional = postgresCommandProvider.provide(backupFile);
		if (commandOptional.isEmpty()) {
			log.error("Skipping PostgreSQL backup for step {}, because no pg_dump command could be built.", stepName);
			return Optional.empty();
		}
		PostgresCommand command = commandOptional.get();
		log.info("Postgres backup command is: {}", command);
		File postgresOutput = backupFileUtils.createTempFile("stapi_pg_output.txt");
		File postgresError = backupFileUtils.createTempFile("stapi_pg_error.txt");
		ProcessBuilder processBuilder = backupFileUtils.createProcessBuilder(command.arguments(), postgresOutput, postgresError);
		processBuilder.environment().putAll(command.environment());
		int exitCode;
		try {
			Process process = processBuilder.start();
			exitCode = process.waitFor();
		} catch (Exception e) {
			log.error("Failed to backup PostgreSQL for step {}.", stepName, e);
			return Optional.empty();
		}

		if (exitCode != 0) {
			log.error("Failed to backup PostgreSQL for step {}. Exit code was {}.", stepName, exitCode);
			return Optional.empty();
		}

		log.info("PostgreSQL backup for step {} successfully performed in {} seconds.", stepName, stopwatch.elapsed(TimeUnit.SECONDS));
		return Optional.of(backupFile);
	}

}
