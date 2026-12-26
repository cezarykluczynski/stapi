package com.cezarykluczynski.stapi.etl.common.service.step.fix.sandbox;

import com.cezarykluczynski.stapi.etl.common.service.step.fix.StepFixProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * Runs code that Claude wrote, and everything that works with its results, as another user and without the environment of this application,
 * which has keys and access to AWS.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class Sandbox {

	private static final String PATH_VARIABLE = "PATH";

	private final StepFixProperties stepFixProperties;

	public Path getDirectory() {
		return Path.of(stepFixProperties.getDirectory(), "sandbox").toAbsolutePath();
	}

	public SandboxResult run(SandboxCommand sandboxCommand) {
		Process process = start(sandboxCommand);
		try {
			boolean finished = process.waitFor(sandboxCommand.timeout().toSeconds(), TimeUnit.SECONDS);
			Integer exitCode = finished ? process.exitValue() : null;
			log.info("Command {} finished with exit code {}.", sandboxCommand.name(), exitCode);
			// output can contain bytes that are not valid in UTF-8
			String output = new String(Files.readAllBytes(createLogFile(sandboxCommand)), StandardCharsets.UTF_8);
			return new SandboxResult(exitCode, output.lines().toList());
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw new IllegalStateException("Interrupted while running " + sandboxCommand.name(), e);
		} finally {
			stop(process);
		}
	}

	/**
	 * Starts a command that runs until it is stopped.
	 */
	public Process start(SandboxCommand sandboxCommand) {
		List<String> command = new ArrayList<>(stepFixProperties.getSandboxCommand());
		command.addAll(sandboxCommand.arguments());
		log.info("Running {}", sandboxCommand);
		try {
			Path logFile = createLogFile(sandboxCommand);
			Files.createDirectories(getLogDirectory());
			ProcessBuilder processBuilder = new ProcessBuilder(command)
					.directory(getDirectory().resolve(sandboxCommand.directory()).toFile())
					.redirectErrorStream(true)
					.redirectOutput(logFile.toFile());
			Map<String, String> environment = processBuilder.environment();
			String path = environment.get(PATH_VARIABLE);
			environment.clear();
			environment.put(PATH_VARIABLE, path);
			environment.putAll(stepFixProperties.getSandboxEnvironment());
			environment.putAll(sandboxCommand.environment());
			Process process = processBuilder.start();
			process.getOutputStream().close();
			return process;
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	public void stop(Process process) {
		process.descendants().forEach(ProcessHandle::destroyForcibly);
		process.destroyForcibly().onExit().join();
	}

	private Path createLogFile(SandboxCommand sandboxCommand) {
		return getLogDirectory().resolve(sandboxCommand.name() + ".log");
	}

	private Path getLogDirectory() {
		return Path.of(stepFixProperties.getDirectory(), "logs");
	}

}
