package com.cezarykluczynski.stapi.etl.common.service.step.fix.repeat;

import com.cezarykluczynski.stapi.etl.common.service.step.check.StepCheckStore;
import com.cezarykluczynski.stapi.etl.common.service.step.fix.StepFixProperties;
import com.cezarykluczynski.stapi.etl.common.service.step.fix.sandbox.Sandbox;
import com.cezarykluczynski.stapi.etl.common.service.step.fix.sandbox.SandboxCommand;
import com.cezarykluczynski.stapi.etl.common.service.step.fix.sandbox.SandboxResult;
import com.cezarykluczynski.stapi.etl.configuration.job.properties.StepProperties;
import com.cezarykluczynski.stapi.etl.configuration.job.properties.StepToStepPropertiesProvider;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Database in which steps are repeated.
 */
@Service
@RequiredArgsConstructor
class SandboxDatabase {

	// the user of the sandbox cannot give tables to the user that made the checkpoint
	private static final Pattern OWNER = Pattern.compile("^ALTER [A-Z ]+ \\S+ OWNER TO \\S+;$", Pattern.MULTILINE);

	private final StepFixProperties stepFixProperties;
	private final StepCheckStore stepCheckStore;
	private final StepToStepPropertiesProvider stepToStepPropertiesProvider;
	private final Sandbox sandbox;

	/**
	 * Replaces everything in the database with the checkpoint that was made before the step.
	 */
	void restoreBefore(int stepOrder) {
		// outside of the sandbox, whose user could replace the file
		Path file = Path.of(stepFixProperties.getDirectory(), "checkpoint.sql").toAbsolutePath();
		try {
			Files.writeString(file, "DROP SCHEMA IF EXISTS stapi CASCADE;\n" + readCheckpointBefore(stepOrder));
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
		StepFixProperties.Database database = stepFixProperties.getDatabase();
		SandboxResult sandboxResult = sandbox.run(new SandboxCommand("restore", "", List.of(stepFixProperties.getPsqlPath(), "--quiet",
				"--no-password", "--set", "ON_ERROR_STOP=1", "--host", database.getHost(), "--port", String.valueOf(database.getPort()),
				"--username", database.getUsername(), "--dbname", database.getName(), "--file", file.toString()),
				Map.of("PGPASSWORD", database.getPassword()), stepFixProperties.getBuildTimeout()));
		if (!sandboxResult.successful()) {
			throw new IllegalStateException(String.format("Restoring the checkpoint before step %d failed: %s", stepOrder,
					String.join(" ", sandboxResult.output())));
		}
	}

	private String readCheckpointBefore(int stepOrder) {
		if (stepOrder == 1) {
			return "CREATE SCHEMA stapi;\n";
		}
		String previousStepName = stepToStepPropertiesProvider.provide().entrySet().stream()
				.filter(step -> isOrder(step.getValue(), stepOrder - 1))
				.map(Map.Entry::getKey)
				.findFirst()
				.orElseThrow();
		String fileName = String.format("step_%02d_%s.sql", stepOrder - 1, previousStepName);
		return stepCheckStore.find(fileName)
				.map(content -> OWNER.matcher(new String(content, StandardCharsets.UTF_8)).replaceAll(""))
				.orElseThrow(() -> new IllegalArgumentException(String.format("There is no checkpoint %s.", fileName)));
	}

	private static boolean isOrder(StepProperties stepProperties, int stepOrder) {
		return stepProperties.getOrder() == stepOrder;
	}

}
