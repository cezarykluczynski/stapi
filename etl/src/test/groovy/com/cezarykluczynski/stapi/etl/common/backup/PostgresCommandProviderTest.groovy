package com.cezarykluczynski.stapi.etl.common.backup

import com.cezarykluczynski.stapi.etl.common.checkpoint.CheckpointRestoreProperties
import spock.lang.Specification

class PostgresCommandProviderTest extends Specification {

	static final String PG_DUMP_PATH = 'C:\\Program Files\\PostgreSQL\\bin\\pg_dump.exe'
	static final String PSQL_PATH = 'C:\\Program Files\\PostgreSQL\\bin\\psql.exe'
	static final String ABSOLUTE_PATH = 'ABSOLUTE_PATH'
	static final String PASSWORD = 'PASSWORD'
	static final String USERNAME = 'USERNAME'
	static final String ROLE = 'ROLE'

	BackupAfterStepProperties backupAfterStepPropertiesMock
	CheckpointRestoreProperties checkpointRestorePropertiesMock
	PostgresConnectionProvider postgresConnectionProviderMock
	PostgresCommandProvider postgresCommandProvider

	void setup() {
		backupAfterStepPropertiesMock = Mock()
		checkpointRestorePropertiesMock = Mock()
		postgresConnectionProviderMock = Mock()
		postgresCommandProvider = new PostgresCommandProvider(backupAfterStepPropertiesMock, checkpointRestorePropertiesMock,
				postgresConnectionProviderMock)
	}

	void "when connection cannot be obtained, nothing is returned"() {
		given:
		File file = Mock()

		when:
		Optional<PostgresCommand> command = postgresCommandProvider.provide(file)

		then:
		1 * postgresConnectionProviderMock.provide() >> Optional.empty()
		0 * _
		command.empty
	}

	void "when connection can be obtained, command with password in environment is returned"() {
		given:
		File file = Mock()
		PostgresConnection connection = new PostgresConnection('db.internal', 5435, 'stapi_db', USERNAME, PASSWORD, 'stapi_schema')

		when:
		PostgresCommand command = postgresCommandProvider.provide(file).get()

		then:
		1 * postgresConnectionProviderMock.provide() >> Optional.of(connection)
		1 * backupAfterStepPropertiesMock.pgDumpPath >> PG_DUMP_PATH
		1 * file.absolutePath >> ABSOLUTE_PATH
		1 * backupAfterStepPropertiesMock.role >> ROLE
		0 * _
		command.arguments() == [PG_DUMP_PATH, '--file', ABSOLUTE_PATH, '--host', 'db.internal', '--port', '5435', '--username', USERNAME,
				'--role', ROLE, '--no-password', '--verbose', '--format=p', '--blobs', '--section=pre-data', '--section=data',
				'--section=post-data', '--encoding', 'UTF8', '--schema', 'stapi_schema', 'stapi_db']
		command.environment() == [PGPASSWORD: PASSWORD]
		!command.toString().contains(PASSWORD)
	}

	void "leaves out username, role and password when they are not set"() {
		given:
		File file = Mock()
		PostgresConnection connection = new PostgresConnection('localhost', 5432, 'stapi', null, '', 'stapi')

		when:
		PostgresCommand command = postgresCommandProvider.provide(file).get()

		then:
		1 * postgresConnectionProviderMock.provide() >> Optional.of(connection)
		1 * backupAfterStepPropertiesMock.pgDumpPath >> PG_DUMP_PATH
		1 * file.absolutePath >> ABSOLUTE_PATH
		1 * backupAfterStepPropertiesMock.role >> ''
		0 * _
		!command.arguments().contains('--username')
		!command.arguments().contains('--role')
		command.environment() == [:]
	}

	void "returns psql command that stops at the first error, with password in environment"() {
		given:
		File file = Mock()
		PostgresConnection connection = new PostgresConnection('db.internal', 5435, 'stapi_db', USERNAME, PASSWORD, 'stapi_schema')

		when:
		PostgresCommand command = postgresCommandProvider.provideRestore(file).get()

		then:
		1 * postgresConnectionProviderMock.provide() >> Optional.of(connection)
		1 * checkpointRestorePropertiesMock.psqlPath >> PSQL_PATH
		1 * file.absolutePath >> ABSOLUTE_PATH
		0 * _
		command.arguments() == [PSQL_PATH, '--host', 'db.internal', '--port', '5435', '--username', USERNAME, '--no-password', '--quiet',
				'--set', 'ON_ERROR_STOP=1', '--dbname', 'stapi_db', '--file', ABSOLUTE_PATH]
		command.environment() == [PGPASSWORD: PASSWORD]
	}

	void "returns no psql command when connection cannot be obtained"() {
		given:
		File file = Mock()

		when:
		Optional<PostgresCommand> command = postgresCommandProvider.provideRestore(file)

		then:
		1 * postgresConnectionProviderMock.provide() >> Optional.empty()
		0 * _
		command.empty
	}

}
