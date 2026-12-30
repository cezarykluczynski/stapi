package com.cezarykluczynski.stapi.etl.common.service.step.check;

import com.cezarykluczynski.stapi.etl.common.checkpoint.CheckpointProperties;
import com.cezarykluczynski.stapi.etl.common.checkpoint.S3CheckpointStore;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

/**
 * Keeps files of the checks where they outlive this process: next to the checkpoints in S3, or in a directory.
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class StepCheckStore {

	/**
	 * What stopped the run, as text for people; read by the state machine in terraform/state-machine.tf.
	 */
	public static final String PROBLEM_FILE_NAME = "problem.txt";

	private final StepCheckProperties stepCheckProperties;
	private final CheckpointProperties checkpointProperties;
	private final ObjectProvider<S3CheckpointStore> s3CheckpointStoreProvider;

	public void save(String name, byte[] content) {
		S3CheckpointStore s3CheckpointStore = s3CheckpointStoreProvider.getIfAvailable();
		if (s3CheckpointStore != null) {
			s3CheckpointStore.uploadFile(name, content);
			return;
		}
		Path file = createPath(checkpointProperties.getRunId(), name);
		try {
			Path parent = file.getParent();
			if (parent != null) {
				Files.createDirectories(parent);
			}
			Files.write(file, content);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	public Optional<byte[]> find(String name) {
		return find(checkpointProperties.getRunId(), name);
	}

	private Optional<byte[]> find(String runId, String name) {
		S3CheckpointStore s3CheckpointStore = s3CheckpointStoreProvider.getIfAvailable();
		if (s3CheckpointStore != null) {
			return s3CheckpointStore.downloadFile(runId, name);
		}
		Path file = createPath(runId, name);
		try {
			return Files.exists(file) ? Optional.of(Files.readAllBytes(file)) : Optional.empty();
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	/**
	 * @param releaseVersion data version of the release, like 2026-12; the run that made it has the same id, unless another one is set
	 */
	public Optional<byte[]> findInPreviousRun(String releaseVersion, String name) {
		String previousRunId = StringUtils.defaultIfBlank(stepCheckProperties.getPreviousRunId(), releaseVersion);
		if (previousRunId.equals(checkpointProperties.getRunId())) {
			// a run repeated after its data was released has nothing to say about itself
			return Optional.empty();
		}
		Optional<byte[]> content = find(previousRunId, name);
		if (content.isEmpty()) {
			log.info("There is no {} in the previous run {}.", name, previousRunId);
		}
		return content;
	}

	private Path createPath(String runId, String name) {
		if (StringUtils.isAnyBlank(stepCheckProperties.getDirectory(), runId)) {
			throw new IllegalStateException("Step checks need etl.checkpoint.s3.enabled, or etl.step-check.directory and etl.checkpoint.run-id.");
		}
		return Path.of(stepCheckProperties.getDirectory(), runId, name);
	}

}
