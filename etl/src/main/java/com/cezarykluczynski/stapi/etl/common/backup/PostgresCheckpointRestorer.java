package com.cezarykluczynski.stapi.etl.common.backup;

import com.cezarykluczynski.stapi.etl.common.checkpoint.S3CheckpointStore;
import com.google.common.base.Stopwatch;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.concurrent.TimeUnit;

/**
 * Restores the latest checkpoint of the run at startup, so that the ETL continues after the last backed up step.
 * {@link RestoreBeforeSchemaInitializationPostProcessor} makes Liquibase and the Spring Batch schema initializer wait for it,
 * so that changesets merged since the checkpoint are applied on top of the restored schema.
 */
@Slf4j
@Service(PostgresCheckpointRestorer.BEAN_NAME)
@RequiredArgsConstructor
@ConditionalOnProperty(value = "etl.checkpoint.restore.enabled", havingValue = "true")
public class PostgresCheckpointRestorer implements InitializingBean {

	static final String BEAN_NAME = "postgresCheckpointRestorer";

	private final ObjectProvider<S3CheckpointStore> s3CheckpointStoreProvider;
	private final PostgresConnectionProvider postgresConnectionProvider;
	private final PostgresCommandProvider postgresCommandProvider;
	private final PostgresSchemaInspector postgresSchemaInspector;
	private final BackupFileUtils backupFileUtils;

	@Override
	public void afterPropertiesSet() throws Exception {
		S3CheckpointStore s3CheckpointStore = s3CheckpointStoreProvider.getIfAvailable();
		if (s3CheckpointStore == null) {
			throw new IllegalStateException("etl.checkpoint.restore.enabled needs etl.checkpoint.s3.enabled.");
		}
		PostgresConnection connection = postgresConnectionProvider.provide()
				.orElseThrow(() -> new IllegalStateException("Cannot restore checkpoint, because the JDBC URL could not be parsed."));
		String schema = connection.schema();
		if (postgresSchemaInspector.countRelations(schema) > 0) {
			throw new IllegalStateException(String.format("Schema %s already has tables; checkpoints are restored only into an empty "
					+ "database. Turn off etl.checkpoint.restore.enabled, or start with an empty database.", schema));
		}
		Optional<String> latestKeyOptional = s3CheckpointStore.findLatestKey();
		if (latestKeyOptional.isEmpty()) {
			log.info("No checkpoint found for this run, so the ETL starts from the first step.");
			return;
		}
		String latestKey = latestKeyOptional.get();
		Path checkpointFile = Files.createTempFile("stapi_checkpoint_", ".sql");
		try {
			// the download refuses to overwrite a file
			Files.delete(checkpointFile);
			s3CheckpointStore.download(latestKey, checkpointFile);
			// the dump creates the schema itself
			postgresSchemaInspector.dropSchemaIfEmpty(schema);
			runPsql(checkpointFile.toFile(), latestKey);
		} finally {
			backupFileUtils.delete(checkpointFile.toFile());
		}
	}

	private void runPsql(File checkpointFile, String key) throws Exception {
		final Stopwatch stopwatch = Stopwatch.createStarted();
		PostgresCommand command = postgresCommandProvider.provideRestore(checkpointFile)
				.orElseThrow(() -> new IllegalStateException("Cannot restore checkpoint, because no psql command could be built."));
		log.info("Restoring checkpoint {} with: {}", key, command);
		File psqlOutput = backupFileUtils.createTempFile("stapi_psql_output.txt");
		File psqlError = backupFileUtils.createTempFile("stapi_psql_error.txt");
		ProcessBuilder processBuilder = backupFileUtils.createProcessBuilder(command.arguments(), psqlOutput, psqlError);
		processBuilder.environment().putAll(command.environment());
		int exitCode = processBuilder.start().waitFor();
		if (exitCode != 0) {
			throw new IllegalStateException(String.format("Restoring checkpoint %s failed, psql exit code was %s; see %s.", key, exitCode,
					psqlError.getAbsolutePath()));
		}
		log.info("Checkpoint {} restored in {} seconds.", key, stopwatch.elapsed(TimeUnit.SECONDS));
	}

}
