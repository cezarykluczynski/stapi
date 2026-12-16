package com.cezarykluczynski.stapi.etl.common.backup;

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

	private final BackupAfterStepProperties backupAfterStepProperties;
	private final PostgresConnectionProvider postgresConnectionProvider;

	Optional<PostgresCommand> provide(File backupFile) {
		return postgresConnectionProvider.provide().map(connection -> new PostgresCommand(arguments(backupFile, connection),
				environment(connection)));
	}

	private List<String> arguments(File backupFile, PostgresConnection connection) {
		final List<String> arguments = Lists.newArrayList(backupAfterStepProperties.getPgDumpPath(), "--file", backupFile.getAbsolutePath(),
				"--host", connection.host(), "--port", String.valueOf(connection.port()));
		addIfNotBlank(arguments, "--username", connection.username());
		addIfNotBlank(arguments, "--role", backupAfterStepProperties.getRole());
		arguments.addAll(List.of("--no-password", "--verbose", "--format=t", "--blobs", "--section=pre-data", "--section=data",
				"--section=post-data", "--encoding", "UTF8", "--schema", connection.schema(), connection.database()));
		return arguments;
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
