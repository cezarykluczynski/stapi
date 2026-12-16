package com.cezarykluczynski.stapi.etl.common.backup;

import com.cezarykluczynski.stapi.etl.common.checkpoint.CheckpointS3Properties;
import com.cezarykluczynski.stapi.etl.configuration.job.properties.StepProperties;
import lombok.RequiredArgsConstructor;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.batch.core.step.StepExecution;
import org.springframework.stereotype.Service;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.nio.file.Files;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
class BackupFileUtils {

	private static final String STEP_FILE_NAME_TEMPLATE = "step_%s_stapi.sql";
	private static final String STEP_OLDER_VERSION_FILE_NAME_TEMPLATE = "step_%s_stapi_%s.sql";
	private static final DateTimeFormatter STEP_OLDER_VERSION_DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("uuuu_MM_dd_HH_mm");
	private static final String PAD_CHAR = "0";
	private static final int PAD_LENGTH = 2;
	private static final String JAVA_IO_TMPDIR = "java.io.tmpdir";

	private final BackupAfterStepProperties backupAfterStepProperties;
	private final CheckpointS3Properties checkpointS3Properties;

	/**
	 * Backup files are kept only in a configured target directory. When checkpoints go to S3 and no target directory is set,
	 * they are written to the temporary directory and deleted after the upload.
	 */
	boolean keepsBackupFiles() {
		return StringUtils.isNotBlank(backupAfterStepProperties.getTargetDirectory());
	}

	void delete(File backupFile) {
		try {
			Files.deleteIfExists(backupFile.toPath());
		} catch (IOException e) {
			log.warn("Could not delete uploaded backup file {}.", backupFile, e);
		}
	}

	boolean validateSourceDirectoryExistence() {
		final String targetDirectory = getTargetDirectory();
		if (StringUtils.isBlank(targetDirectory)) {
			// checked explicitly, because since Java 24 an empty path is the working directory
			log.error("No target directory set in etl.backup-after-step.targetDirectory. Skipping PostgreSQL step backup.");
			return false;
		}
		File directory = new File(targetDirectory);
		if (!directory.exists()) {
			log.error("Target directory {} should exists. Skipping PostgreSQL step backup.", targetDirectory);
			return false;
		}
		if (!directory.isDirectory()) {
			log.error("File {} should be a directory. Skipping PostgreSQL step backup.", targetDirectory);
			return false;
		}

		return true;
	}

	Optional<File> createBackupFile(StepExecution stepExecution, StepProperties stepProperties) {
		final String targetDirectory = getTargetDirectory();
		File directory = new File(targetDirectory);
		String stepName = stepExecution.getStepName();
		String backupStepFileName = getFileName(stepProperties);
		File backupFile = new File(directory, backupStepFileName);
		if (backupFile.exists()) {
			ZonedDateTime lastModified = Instant.ofEpochMilli(backupFile.lastModified()).atZone(ZoneId.systemDefault());
			String backupStepOlderVersionFileName = getOlderVersionFileName(stepProperties, lastModified);
			File dest = new File(directory, backupStepOlderVersionFileName);
			if (!backupFile.renameTo(dest)) {
				log.error("Could not rename {} to {}, skipping PostgreSQL backup for step {}.",
						backupStepFileName, backupStepOlderVersionFileName, stepName);
				return Optional.empty();
			}
		}
		return Optional.of(backupFile);
	}

	@SneakyThrows
	File createTempFile(String fileName) {
		File directory = new File(System.getProperty(JAVA_IO_TMPDIR));
		File file = new File(directory, fileName);
		if (!file.exists()) {
			if (!file.createNewFile()) {
				throw new FileNotFoundException();
			}
		}
		return file;
	}

	ProcessBuilder createProcessBuilder(List<String> command, File output, File error) {
		ProcessBuilder processBuilder = new ProcessBuilder(command);
		processBuilder.redirectOutput(ProcessBuilder.Redirect.to(output));
		processBuilder.redirectError(ProcessBuilder.Redirect.to(error));
		return processBuilder;
	}

	private String getTargetDirectory() {
		String targetDirectory = backupAfterStepProperties.getTargetDirectory();
		if (StringUtils.isBlank(targetDirectory) && checkpointS3Properties.isEnabled()) {
			return System.getProperty(JAVA_IO_TMPDIR);
		}
		return StringUtils.defaultString(targetDirectory);
	}

	private String getFileName(StepProperties stepProperties) {
		String stepNumber = StringUtils.leftPad(String.valueOf(stepProperties.getOrder()), PAD_LENGTH, PAD_CHAR);
		return String.format(STEP_FILE_NAME_TEMPLATE, stepNumber);
	}

	private String getOlderVersionFileName(StepProperties stepProperties, ZonedDateTime lastModified) {
		String stepNumber = StringUtils.leftPad(String.valueOf(stepProperties.getOrder()), PAD_LENGTH, PAD_CHAR);
		return String.format(STEP_OLDER_VERSION_FILE_NAME_TEMPLATE, stepNumber, STEP_OLDER_VERSION_DATE_TIME_FORMATTER.format(lastModified));
	}
}
