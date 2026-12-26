package com.cezarykluczynski.stapi.etl.common.service.step.fix.sandbox;

import com.cezarykluczynski.stapi.etl.common.service.step.fix.StepFixProperties;
import com.cezarykluczynski.stapi.etl.common.service.step.fix.workspace.FixWorkspace;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Copies the workspace to the sandbox, and runs Gradle there.
 */
@Service
@RequiredArgsConstructor
public class SandboxBuild {

	static final String CODE_DIRECTORY = "code";

	private static final int MAX_LINES = 150;
	private static final String INIT_SCRIPT = "init.gradle";
	private static final Pattern NOISE = Pattern.compile("STANDARD_OUT|STANDARD_ERROR|[Dd]aemon|Deprecated Gradle|--warning-mode|--scan"
			+ "|^For more on this|^Note: "
			+ "|^\\s+\\d\\d:\\d\\d:\\d\\d|^> Task .*[a-zA-Z]$|^> Task .*UP-TO-DATE$|^$");
	private static final List<String> STATIC_CHECKS = List.of("checkstyleMain", "spotbugsMain", "codenarcTest");

	private final StepFixProperties stepFixProperties;
	private final FixWorkspace fixWorkspace;
	private final Sandbox sandbox;
	private final BuildReportReader buildReportReader;

	/**
	 * @param tests patterns for class names, all tests of the module when empty
	 */
	public BuildResult test(String module, List<String> tests) {
		List<String> arguments = new ArrayList<>(List.of(String.format(":%s:test", module)));
		tests.forEach(test -> arguments.addAll(List.of("--tests", test)));
		return createResult(runGradle(arguments), List.of());
	}

	public BuildResult runStaticChecks(List<String> modules) {
		SandboxResult sandboxResult = runGradle(modules.stream()
				.flatMap(module -> STATIC_CHECKS.stream().map(check -> String.format(":%s:%s", module, check)))
				.toList());
		return createResult(sandboxResult, modules);
	}

	/**
	 * @param fileName of the application, in the sandbox
	 */
	public BuildResult buildApplication(String fileName) {
		// the frontend is not needed
		BuildResult buildResult = createResult(runGradle(List.of(":server:bootWar", "-x", "npmBuild")), List.of());
		if (buildResult.successful()) {
			run("copy", "", "cp", CODE_DIRECTORY + "/server/build/libs/stapi.war", fileName);
		}
		return buildResult;
	}

	private SandboxResult runGradle(List<String> arguments) {
		// safe.directory, because the workspace belongs to another user
		run("export", "", "git", "-c", "safe.directory=*", "-C", fixWorkspace.getDirectory().toAbsolutePath().toString(), "checkout-index", "--all",
				"--force", String.format("--prefix=%s/%s/", sandbox.getDirectory(), CODE_DIRECTORY));
		List<String> command = Stream.concat(Stream.of("./gradlew", "--no-daemon", "--console=plain", "--continue", "--init-script",
				writeInitScript()), arguments.stream()).toList();
		return sandbox.run(new SandboxCommand("gradle", CODE_DIRECTORY, command, Map.of(), stepFixProperties.getBuildTimeout()));
	}

	/**
	 * Outside of the sandbox, whose user could replace it.
	 */
	private String writeInitScript() {
		Path file = Path.of(stepFixProperties.getDirectory(), INIT_SCRIPT).toAbsolutePath();
		try {
			Files.write(file, new ClassPathResource("step-fix/" + INIT_SCRIPT).getContentAsByteArray());
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
		return file.toString();
	}

	private void run(String name, String directory, String... arguments) {
		SandboxResult sandboxResult = sandbox.run(new SandboxCommand(name, directory, Arrays.asList(arguments), Map.of(),
				stepFixProperties.getBuildTimeout()));
		if (!sandboxResult.successful()) {
			throw new IllegalStateException(String.format("Command %s failed: %s", name, String.join(" ", sandboxResult.output())));
		}
	}

	private BuildResult createResult(SandboxResult sandboxResult, List<String> modulesWithReports) {
		if (sandboxResult.successful()) {
			return new BuildResult(true, "");
		}
		List<String> problems = new ArrayList<>();
		if (sandboxResult.exitCode() == null) {
			problems.add("Gradle did not finish in time.");
		}
		modulesWithReports.forEach(module -> problems.addAll(buildReportReader.read(module)));
		List<String> lines = sandboxResult.output().stream().filter(line -> !NOISE.matcher(line).find()).toList();
		if (lines.size() > MAX_LINES) {
			problems.add(String.format("[%d lines left out]", lines.size() - MAX_LINES));
		}
		problems.addAll(lines.subList(Math.max(0, lines.size() - MAX_LINES), lines.size()));
		return new BuildResult(false, String.join("\n", problems));
	}

}
