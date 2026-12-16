package com.cezarykluczynski.stapi.etl.common.backup;

import com.cezarykluczynski.stapi.etl.common.checkpoint.CheckpointRestoreProperties;
import com.google.common.collect.Lists;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

import java.io.File;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
@RequiredArgsConstructor
class PostgresCommandProvider {

	private static final String PG_PASSWORD = "PGPASSWORD";
	private static final String FILE = "--file";
	private static final String NO_PASSWORD = "--no-password";

	private final BackupAfterStepProperties backupAfterStepProperties;
	private final CheckpointRestoreProperties checkpointRestoreProperties;
	private final PostgresConnectionProvider postgresConnectionProvider;

	Optional<PostgresCommand> provide(File backupFile) {
		return postgresConnectionProvider.provide().map(connection -> new PostgresCommand(arguments(backupFile, connection),
				environment(connection)));
	}

	/**
	 * psql command that runs a plain SQL dump, stopping at the first error.
	 */
	Optional<PostgresCommand> provideRestore(File sqlFile) {
		return postgresConnectionProvider.provide().map(connection -> new PostgresCommand(restoreArguments(sqlFile, connection),
				environment(connection)));
	}

	private List<String> restoreArguments(File sqlFile, PostgresConnection connection) {
		final List<String> arguments = Lists.newArrayList(checkpointRestoreProperties.getPsqlPath());
		addConnection(arguments, connection);
		arguments.addAll(List.of(NO_PASSWORD, "--quiet", "--set", "ON_ERROR_STOP=1", "--dbname", connection.database(), FILE,
				sqlFile.getAbsolutePath()));
		return arguments;
	}

	private List<String> arguments(File backupFile, PostgresConnection connection) {
		final List<String> arguments = Lists.newArrayList(backupAfterStepProperties.getPgDumpPath(), FILE, backupFile.getAbsolutePath());
		addConnection(arguments, connection);
		addIfNotBlank(arguments, "--role", backupAfterStepProperties.getRole());
		arguments.addAll(List.of(NO_PASSWORD, "--verbose", "--format=p", "--blobs", "--section=pre-data", "--section=data",
				"--section=post-data", "--encoding", "UTF8", "--schema", connection.schema(), connection.database()));
		return arguments;
	}

	private static void addConnection(List<String> arguments, PostgresConnection connection) {
		arguments.addAll(List.of("--host", connection.host(), "--port", String.valueOf(connection.port())));
		addIfNotBlank(arguments, "--username", connection.username());
	}

	private static void addIfNotBlank(List<String> arguments, String option, String value) {
		if (StringUtils.isNotBlank(value)) {
			arguments.add(option);
			arguments.add(value);
		}
	}

	private static Map<String, String> environment(PostgresConnection connection) {
		// passed through the environment, so that it never shows up in the logged command or in the process list
		return StringUtils.isEmpty(connection.password()) ? Map.of() : Map.of(PG_PASSWORD, connection.password());
	}

}
