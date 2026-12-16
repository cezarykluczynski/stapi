package com.cezarykluczynski.stapi.etl.common.backup;

import java.util.List;
import java.util.Map;

/**
 * A PostgreSQL command line tool invocation: arguments, and environment variables to add for the process.
 */
record PostgresCommand(List<String> arguments, Map<String, String> environment) {

	PostgresCommand {
		arguments = List.copyOf(arguments);
		environment = Map.copyOf(environment);
	}

	@Override
	public String toString() {
		// environment holds the password, so only the arguments are shown
		return String.join(" ", arguments);
	}

}
