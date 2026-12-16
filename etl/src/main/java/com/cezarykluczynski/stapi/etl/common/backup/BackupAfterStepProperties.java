package com.cezarykluczynski.stapi.etl.common.backup;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Data
@ConfigurationProperties(prefix = "etl.backup-after-step")
public class BackupAfterStepProperties {

	private boolean enabled;

	private String targetDirectory;

	private String pgDumpPath;

	/**
	 * Role passed to pg_dump as --role; empty means none.
	 */
	private String role;

	/**
	 * In headless mode, stops the ETL (exit code 5) when the backup or its upload fails; a run without checkpoints
	 * cannot be resumed.
	 */
	private boolean failOnError;

}
