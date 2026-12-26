package com.cezarykluczynski.stapi.etl.common.service.step.check.tool;

import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

@Service
public class GitCommandRunner {

	/**
	 * @param highestExitCode exit codes above it are failures
	 * @return all output
	 */
	public String run(Path directory, int highestExitCode, List<String> arguments) {
		List<String> command = new ArrayList<>(List.of("git", "--no-pager", "-c", "core.quotepath=off"));
		command.addAll(arguments);
		try {
			Process process = new ProcessBuilder(command)
					.directory(directory.toFile())
					.redirectErrorStream(true)
					.start();
			process.getOutputStream().close();
			String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
			if (process.waitFor() > highestExitCode) {
				throw new IllegalArgumentException(output.strip());
			}
			return output;
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw new IllegalStateException("Interrupted while running git", e);
		}
	}

}
