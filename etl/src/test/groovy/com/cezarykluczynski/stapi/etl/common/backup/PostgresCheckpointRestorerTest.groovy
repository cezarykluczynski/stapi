package com.cezarykluczynski.stapi.etl.common.backup

import com.cezarykluczynski.stapi.etl.common.checkpoint.S3CheckpointStore
import org.springframework.beans.factory.ObjectProvider
import spock.lang.Specification

import java.nio.file.Path

class PostgresCheckpointRestorerTest extends Specification {

	static final String SCHEMA = 'stapi'
	static final String KEY = '2026-12/step_03_CREATE_SEASONS.sql'
	static final PostgresConnection CONNECTION = new PostgresConnection('localhost', 5432, 'stapi', 'postgres', 'PASSWORD', SCHEMA)
	// stands in for psql: the JVM running the tests exits with 0 for -version, and with 1 for an unknown option
	static final String JAVA = ProcessHandle.current().info().command().orElseThrow()
	static final List<String> SUCCEEDING_COMMAND = List.of(JAVA, '-version')
	static final List<String> FAILING_COMMAND = List.of(JAVA, '-unknownOption')

	ObjectProvider<S3CheckpointStore> s3CheckpointStoreProviderMock
	S3CheckpointStore s3CheckpointStoreMock
	PostgresConnectionProvider postgresConnectionProviderMock
	PostgresCommandProvider postgresCommandProviderMock
	PostgresSchemaInspector postgresSchemaInspectorMock
	BackupFileUtils backupFileUtilsMock
	PostgresCheckpointRestorer postgresCheckpointRestorer

	void setup() {
		s3CheckpointStoreProviderMock = Mock()
		s3CheckpointStoreMock = Mock()
		postgresConnectionProviderMock = Mock()
		postgresCommandProviderMock = Mock()
		postgresSchemaInspectorMock = Mock()
		backupFileUtilsMock = Mock()
		postgresCheckpointRestorer = new PostgresCheckpointRestorer(s3CheckpointStoreProviderMock, postgresConnectionProviderMock,
				postgresCommandProviderMock, postgresSchemaInspectorMock, backupFileUtilsMock)
	}

	void "fails when checkpoints in S3 are not enabled"() {
		when:
		postgresCheckpointRestorer.afterPropertiesSet()

		then:
		1 * s3CheckpointStoreProviderMock.ifAvailable >> null
		0 * _
		thrown(IllegalStateException)
	}

	void "fails when connection cannot be obtained"() {
		when:
		postgresCheckpointRestorer.afterPropertiesSet()

		then:
		1 * s3CheckpointStoreProviderMock.ifAvailable >> s3CheckpointStoreMock
		1 * postgresConnectionProviderMock.provide() >> Optional.empty()
		0 * _
		thrown(IllegalStateException)
	}

	void "fails when schema already has tables, without touching S3"() {
		when:
		postgresCheckpointRestorer.afterPropertiesSet()

		then:
		1 * s3CheckpointStoreProviderMock.ifAvailable >> s3CheckpointStoreMock
		1 * postgresConnectionProviderMock.provide() >> Optional.of(CONNECTION)
		1 * postgresSchemaInspectorMock.countRelations(SCHEMA) >> 1L
		0 * _
		IllegalStateException exception = thrown(IllegalStateException)
		exception.message.contains('empty database')
	}

	void "starts from scratch when run has no checkpoint"() {
		when:
		postgresCheckpointRestorer.afterPropertiesSet()

		then:
		1 * s3CheckpointStoreProviderMock.ifAvailable >> s3CheckpointStoreMock
		1 * postgresConnectionProviderMock.provide() >> Optional.of(CONNECTION)
		1 * postgresSchemaInspectorMock.countRelations(SCHEMA) >> 0L
		1 * s3CheckpointStoreMock.findLatestKey() >> Optional.empty()
		0 * _
		notThrown(Exception)
	}

	void "downloads latest checkpoint, drops empty schema, runs psql, then deletes the file"() {
		given:
		ProcessBuilder processBuilder = new ProcessBuilder(SUCCEEDING_COMMAND)
		File downloadedFile = null

		when:
		postgresCheckpointRestorer.afterPropertiesSet()

		then:
		1 * s3CheckpointStoreProviderMock.ifAvailable >> s3CheckpointStoreMock
		1 * postgresConnectionProviderMock.provide() >> Optional.of(CONNECTION)
		1 * postgresSchemaInspectorMock.countRelations(SCHEMA) >> 0L
		1 * s3CheckpointStoreMock.findLatestKey() >> Optional.of(KEY)

		then:
		1 * s3CheckpointStoreMock.download(KEY, _ as Path) >> { String key, Path path ->
			assert !path.toFile().exists()
			downloadedFile = path.toFile()
		}

		then:
		1 * postgresSchemaInspectorMock.dropSchemaIfEmpty(SCHEMA)

		then:
		interaction {
			expectPsql(processBuilder, SUCCEEDING_COMMAND)
		}

		then:
		1 * backupFileUtilsMock.delete(_ as File) >> { File file ->
			assert file == downloadedFile
		}
		0 * _
		processBuilder.environment()['PGPASSWORD'] == 'PASSWORD'
	}

	void "fails when psql fails, and still deletes the file"() {
		given:
		ProcessBuilder processBuilder = new ProcessBuilder(FAILING_COMMAND)

		when:
		postgresCheckpointRestorer.afterPropertiesSet()

		then:
		1 * s3CheckpointStoreProviderMock.ifAvailable >> s3CheckpointStoreMock
		1 * postgresConnectionProviderMock.provide() >> Optional.of(CONNECTION)
		1 * postgresSchemaInspectorMock.countRelations(SCHEMA) >> 0L
		1 * s3CheckpointStoreMock.findLatestKey() >> Optional.of(KEY)
		1 * s3CheckpointStoreMock.download(KEY, _ as Path)
		1 * postgresSchemaInspectorMock.dropSchemaIfEmpty(SCHEMA)
		interaction {
			expectPsql(processBuilder, FAILING_COMMAND)
		}
		1 * backupFileUtilsMock.delete(_ as File)
		0 * _
		IllegalStateException exception = thrown(IllegalStateException)
		exception.message.contains(KEY)
	}

	private void expectPsql(ProcessBuilder processBuilder, List<String> arguments) {
		File psqlOutput = Mock()
		File psqlError = Mock()
		1 * postgresCommandProviderMock.provideRestore(_ as File) >> Optional.of(new PostgresCommand(arguments, [PGPASSWORD: 'PASSWORD']))
		1 * backupFileUtilsMock.createTempFile('stapi_psql_output.txt') >> psqlOutput
		1 * backupFileUtilsMock.createTempFile('stapi_psql_error.txt') >> psqlError
		1 * backupFileUtilsMock.createProcessBuilder(arguments, psqlOutput, psqlError) >> processBuilder
		_ * psqlError.absolutePath >> 'stapi_psql_error.txt'
	}

}
