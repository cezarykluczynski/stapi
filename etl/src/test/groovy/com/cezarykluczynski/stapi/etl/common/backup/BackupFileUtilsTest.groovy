package com.cezarykluczynski.stapi.etl.common.backup

import com.cezarykluczynski.stapi.etl.common.checkpoint.CheckpointS3Properties
import com.cezarykluczynski.stapi.etl.configuration.job.properties.StepProperties
import org.apache.commons.lang3.RandomUtils
import org.springframework.batch.core.step.StepExecution
import spock.lang.Specification

import java.time.ZoneId
import java.time.ZonedDateTime

class BackupFileUtilsTest extends Specification {

	static final String STEP_NAME = 'STEP_NAME'

	BackupAfterStepProperties backupAfterStepPropertiesMock
	CheckpointS3Properties checkpointS3Properties

	BackupFileUtils backupFileUtils

	void setup() {
		backupAfterStepPropertiesMock = Mock()
		checkpointS3Properties = new CheckpointS3Properties()
		backupFileUtils = new BackupFileUtils(backupAfterStepPropertiesMock, checkpointS3Properties)
	}

	void "validates directory existence of an existing directory"() {
		when:
		boolean result = backupFileUtils.validateSourceDirectoryExistence()

		then:
		1 * backupAfterStepPropertiesMock.targetDirectory >> new File(System.getProperty('java.io.tmpdir')).absolutePath
		0 * _
		result
	}

	void "validates directory existence of an non-existing directory"() {
		when:
		boolean result = backupFileUtils.validateSourceDirectoryExistence()

		then:
		1 * backupAfterStepPropertiesMock.targetDirectory >> new File(System.getProperty('java.io.tmpdir'), UUID.randomUUID().toString()).absolutePath
		0 * _
		!result
	}

	void "uses the temporary directory when no target directory is set and checkpoints go to S3"() {
		given:
		checkpointS3Properties.enabled = true
		StepExecution stepExecution = new StepExecution(STEP_NAME, null)
		StepProperties stepProperties = new StepProperties(order: 99)

		when:
		Optional<File> fileOptional = backupFileUtils.createBackupFile(stepExecution, stepProperties)

		then:
		1 * backupAfterStepPropertiesMock.targetDirectory >> ''
		0 * _
		fileOptional.get().parentFile == new File(System.getProperty('java.io.tmpdir'))
	}

	void "does not validate an empty target directory when checkpoints do not go to S3"() {
		when:
		boolean result = backupFileUtils.validateSourceDirectoryExistence()

		then:
		1 * backupAfterStepPropertiesMock.targetDirectory >> null
		0 * _
		!result
	}

	void "keeps backup files only when target directory is set"() {
		when:
		boolean result = backupFileUtils.keepsBackupFiles()

		then:
		1 * backupAfterStepPropertiesMock.targetDirectory >> targetDirectory
		0 * _
		result == keeps

		where:
		targetDirectory | keeps
		'/backups'      | true
		''              | false
		null            | false
	}

	void "deletes file"() {
		given:
		File file = File.createTempFile('stapi', '.sql')

		when:
		backupFileUtils.delete(file)

		then:
		0 * _
		!file.exists()
	}

	void "creates temp file, then backup file"() {
		given:
		String fileName = UUID.randomUUID()
		StepExecution stepExecution = new StepExecution(STEP_NAME, null)
		StepProperties stepProperties = new StepProperties(order: RandomUtils.nextInt(0, 100))

		when:
		File tempFile = backupFileUtils.createTempFile(fileName)

		then:
		tempFile.exists()

		when:
		Optional<File> fileOptional = backupFileUtils.createBackupFile(stepExecution, stepProperties)

		then:
		1 * backupAfterStepPropertiesMock.targetDirectory >> new File(System.getProperty('java.io.tmpdir'), UUID.randomUUID().toString()).absolutePath
		0 * _
		fileOptional.present
	}

	void "renames an existing backup file using its own modification time"() {
		given:
		File directory = File.createTempDir()
		File existingBackup = new File(directory, 'step_07_stapi.sql')
		existingBackup.text = 'old'
		long lastModified = ZonedDateTime.of(2026, 1, 2, 3, 4, 0, 0, ZoneId.systemDefault()).toInstant().toEpochMilli()
		existingBackup.lastModified = lastModified
		StepExecution stepExecution = new StepExecution(STEP_NAME, null)
		StepProperties stepProperties = new StepProperties(order: 7)

		when:
		Optional<File> fileOptional = backupFileUtils.createBackupFile(stepExecution, stepProperties)

		then:
		1 * backupAfterStepPropertiesMock.targetDirectory >> directory.absolutePath
		0 * _
		fileOptional.get() == existingBackup
		!existingBackup.exists()
		new File(directory, 'step_07_stapi_2026_01_02_03_04.sql').text == 'old'

		cleanup:
		directory.deleteDir()
	}

	void "creates process builder"() {
		given:
		File output = Mock()
		File error = Mock()

		when:
		ProcessBuilder processBuilder = backupFileUtils.createProcessBuilder(['echo', 'test'], output, error)

		then:
		0 * _
		processBuilder != null
	}

}
