package com.cezarykluczynski.stapi.etl.common.service.step.check.tool;

import com.cezarykluczynski.stapi.etl.common.service.step.check.StepCheckProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Reads committed files of the repository with git. Files that are not committed, like local properties with passwords, cannot be read.
 */
@Service
@RequiredArgsConstructor
public class GitRepository {

	private static final String REVISION = "HEAD";
	private static final String REVISION_PREFIX = REVISION + ":";
	private static final String PATHS = "--";

	private final StepCheckProperties stepCheckProperties;

	/**
	 * @param path file or folder to search in, empty for all
	 * @return file, line number and line of each match
	 */
	public List<String> search(String pattern, String path) {
		// 1 means that nothing was found
		return run(1, withPath(path, "grep", "-n", "-I", "-E", "-e", pattern, REVISION)).stream()
				.map(line -> line.substring(REVISION_PREFIX.length()))
				.toList();
	}

	public String readCommit() {
		return run(0, List.of("rev-parse", "--short", REVISION)).getFirst();
	}

	public List<String> readFile(String file) {
		return run(0, List.of("show", REVISION_PREFIX + file));
	}

	/**
	 * @return commits since that day, with their changes when a path is given
	 */
	public List<String> readHistory(String path, LocalDate since) {
		String format = "--format=commit %h of %cs: %s";
		String sinceMidnight = "--since=" + since + "T00:00:00Z";
		return run(0, withPath(path, "log", path.isEmpty() ? "--no-patch" : "--patch", format, sinceMidnight));
	}

	private static List<String> withPath(String path, String... arguments) {
		List<String> allArguments = new ArrayList<>(List.of(arguments));
		if (!path.isEmpty()) {
			allArguments.add(PATHS);
			allArguments.add(path);
		}
		return allArguments;
	}

	private List<String> run(int highestExitCode, List<String> arguments) {
		List<String> command = new ArrayList<>(List.of("git", "--no-pager", "-c", "core.quotepath=off"));
		command.addAll(arguments);
		try {
			Process process = new ProcessBuilder(command)
					.directory(Path.of(stepCheckProperties.getRepositoryDirectory()).toFile())
					.redirectErrorStream(true)
					.start();
			process.getOutputStream().close();
			List<String> lines = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8).lines().toList();
			if (process.waitFor() > highestExitCode) {
				throw new IllegalArgumentException(String.join("\n", lines));
			}
			return lines;
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw new IllegalStateException("Interrupted while running git", e);
		}
	}

}
