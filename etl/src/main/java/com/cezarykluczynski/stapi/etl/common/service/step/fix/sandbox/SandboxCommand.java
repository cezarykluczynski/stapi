package com.cezarykluczynski.stapi.etl.common.service.step.fix.sandbox;

import java.time.Duration;
import java.util.List;
import java.util.Map;

/**
 * @param name for the log file
 * @param directory in the sandbox, empty for the sandbox itself
 */
public record SandboxCommand(String name, String directory, List<String> arguments, Map<String, String> environment, Duration timeout) {

	public SandboxCommand {
		arguments = List.copyOf(arguments);
		environment = Map.copyOf(environment);
	}

	@Override
	public String toString() {
		// the environment can contain a password
		return name + ": " + String.join(" ", arguments);
	}

}
