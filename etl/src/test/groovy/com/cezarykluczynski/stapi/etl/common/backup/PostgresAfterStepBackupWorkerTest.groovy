package com.cezarykluczynski.stapi.etl.common.backup

import com.cezarykluczynski.stapi.etl.common.checkpoint.S3CheckpointStore
import com.cezarykluczynski.stapi.etl.configuration.job.properties.StepProperties
import org.springframework.batch.core.step.StepExecution
import org.springframework.beans.factory.ObjectProvider
import spock.lang.Specification

class PostgresAfterStepBackupWorkerTest extends Specification {

	static final String STEP_NAME = 'STEP_NAME'
	static final Integer STEP_ORDER = 7
	// stands in for pg_dump: the JVM running the tests exits with 0 for -version, and with 1 for an unknown option
	static final String JAVA = ProcessHandle.current().info().command().orElseThrow()
	static final List<String> SUCCEEDING_COMMAND = List.of(JAVA, '-version')
	static final List<String> FAILING_COMMAND = List.of(JAVA, '-unknownOption')

	BackupFileUtils backupFileUtilsMock
	PostgresCommandProvider postgresCommandProviderMock
	ObjectProvider<S3CheckpointStore> s3CheckpointStoreProviderMock
	S3CheckpointStore s3CheckpointStoreMock
	PostgresAfterStepBackupWorker postgresAfterStepBackupWorker

	void setup() {
		backupFileUtilsMock = Mock()
		postgresCommandProviderMock = Mock()
		s3CheckpointStoreProviderMock = Mock()
		s3CheckpointStoreMock = Mock()
		postgresAfterStepBackupWorker = new PostgresAfterStepBackupWorker(backupFileUtilsMock, postgresCommandProviderMock,
				s3CheckpointStoreProviderMock)
	}

	void "does nothing more when target directory does not exist"() {
		given:
		StepExecution stepExecution = new StepExecution(STEP_NAME, null)
		StepProperties stepProperties = Mock()

		when:
		boolean result = postgresAfterStepBackupWorker.backupStep(stepExecution, stepProperties)

		then:
		1 * backupFileUtilsMock.validateSourceDirectoryExistence() >> false
		0 * _
		!result
	}

	void "does nothing more when backup file cannot be created"() {
		given:
		StepExecution stepExecution = new StepExecution(STEP_NAME, null)
		StepProperties stepProperties = Mock()

		when:
		boolean result = postgresAfterStepBackupWorker.backupStep(stepExecution, stepProperties)

		then:
		1 * backupFileUtilsMock.validateSourceDirectoryExistence() >> true
		1 * backupFileUtilsMock.createBackupFile(stepExecution, stepProperties) >> Optional.empty()
		0 * _
		!result
	}

	void "does nothing more when command cannot be built"() {
		given:
		StepExecution stepExecution = new StepExecution(STEP_NAME, null)
		StepProperties stepProperties = Mock()
		File backupFile = Mock()

		when:
		boolean result = postgresAfterStepBackupWorker.backupStep(stepExecution, stepProperties)

		then:
		1 * backupFileUtilsMock.validateSourceDirectoryExistence() >> true
		1 * backupFileUtilsMock.createBackupFile(stepExecution, stepProperties) >> Optional.of(backupFile)
		1 * postgresCommandProviderMock.provide(backupFile) >> Optional.empty()
		0 * _
		!result
	}

	void "does not upload when command fails"() {
		given:
		StepExecution stepExecution = new StepExecution(STEP_NAME, null)
		StepProperties stepProperties = new StepProperties(order: STEP_ORDER)
		File backupFile = Mock()
		ProcessBuilder processBuilder = new ProcessBuilder(FAILING_COMMAND)

		when:
		boolean result = postgresAfterStepBackupWorker.backupStep(stepExecution, stepProperties)

		then:
		interaction {
			expectCommandRun(stepExecution, stepProperties, backupFile, FAILING_COMMAND, processBuilder)
		}
		0 * _
		!result
	}

	void "executes command with password in environment, and does not upload when checkpoints in S3 are off"() {
		given:
		StepExecution stepExecution = new StepExecution(STEP_NAME, null)
		StepProperties stepProperties = new StepProperties(order: STEP_ORDER)
		File backupFile = Mock()
		ProcessBuilder processBuilder = new ProcessBuilder(SUCCEEDING_COMMAND)

		when:
		boolean result = postgresAfterStepBackupWorker.backupStep(stepExecution, stepProperties)

		then:
		interaction {
			expectCommandRun(stepExecution, stepProperties, backupFile, SUCCEEDING_COMMAND, processBuilder)
		}
		1 * s3CheckpointStoreProviderMock.ifAvailable >> null
		0 * _
		result
		processBuilder.environment()['PGPASSWORD'] == 'PASSWORD'
	}

	void "uploads backup, then deletes it when backup files are not kept"() {
		given:
		StepExecution stepExecution = new StepExecution(STEP_NAME, null)
		StepProperties stepProperties = new StepProperties(order: STEP_ORDER)
		File backupFile = Mock()
		ProcessBuilder processBuilder = new ProcessBuilder(SUCCEEDING_COMMAND)

		when:
		boolean result = postgresAfterStepBackupWorker.backupStep(stepExecution, stepProperties)

		then:
		interaction {
			expectCommandRun(stepExecution, stepProperties, backupFile, SUCCEEDING_COMMAND, processBuilder)
		}
		1 * s3CheckpointStoreProviderMock.ifAvailable >> s3CheckpointStoreMock
		1 * s3CheckpointStoreMock.upload(backupFile, STEP_ORDER, STEP_NAME) >> true
		1 * backupFileUtilsMock.keepsBackupFiles() >> false
		1 * backupFileUtilsMock.delete(backupFile)
		0 * _
		result
	}

	void "uploads backup, and keeps it when backup files are kept"() {
		given:
		StepExecution stepExecution = new StepExecution(STEP_NAME, null)
		StepProperties stepProperties = new StepProperties(order: STEP_ORDER)
		File backupFile = Mock()
		ProcessBuilder processBuilder = new ProcessBuilder(SUCCEEDING_COMMAND)

		when:
		boolean result = postgresAfterStepBackupWorker.backupStep(stepExecution, stepProperties)

		then:
		interaction {
			expectCommandRun(stepExecution, stepProperties, backupFile, SUCCEEDING_COMMAND, processBuilder)
		}
		1 * s3CheckpointStoreProviderMock.ifAvailable >> s3CheckpointStoreMock
		1 * s3CheckpointStoreMock.upload(backupFile, STEP_ORDER, STEP_NAME) >> true
		1 * backupFileUtilsMock.keepsBackupFiles() >> true
		0 * _
		result
	}

	void "returns false and keeps backup when upload fails"() {
		given:
		StepExecution stepExecution = new StepExecution(STEP_NAME, null)
		StepProperties stepProperties = new StepProperties(order: STEP_ORDER)
		File backupFile = Mock()
		ProcessBuilder processBuilder = new ProcessBuilder(SUCCEEDING_COMMAND)

		when:
		boolean result = postgresAfterStepBackupWorker.backupStep(stepExecution, stepProperties)

		then:
		interaction {
			expectCommandRun(stepExecution, stepProperties, backupFile, SUCCEEDING_COMMAND, processBuilder)
		}
		1 * s3CheckpointStoreProviderMock.ifAvailable >> s3CheckpointStoreMock
		1 * s3CheckpointStoreMock.upload(backupFile, STEP_ORDER, STEP_NAME) >> false
		0 * _
		!result
	}

	private void expectCommandRun(StepExecution stepExecution, StepProperties stepProperties, File backupFile, List<String> arguments,
			ProcessBuilder processBuilder) {
		File postgresOutput = Mock()
		File postgresError = Mock()
		PostgresCommand command = new PostgresCommand(arguments, [PGPASSWORD: 'PASSWORD'])
		1 * backupFileUtilsMock.validateSourceDirectoryExistence() >> true
		1 * backupFileUtilsMock.createBackupFile(stepExecution, stepProperties) >> Optional.of(backupFile)
		1 * postgresCommandProviderMock.provide(backupFile) >> Optional.of(command)
		1 * backupFileUtilsMock.createTempFile('stapi_pg_output.txt') >> postgresOutput
		1 * backupFileUtilsMock.createTempFile('stapi_pg_error.txt') >> postgresError
		1 * backupFileUtilsMock.createProcessBuilder(arguments, postgresOutput, postgresError) >> processBuilder
	}

}
