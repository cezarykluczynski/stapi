package com.cezarykluczynski.stapi.etl.common.checkpoint;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Data
@ConfigurationProperties(prefix = "etl.checkpoint.restore")
public class CheckpointRestoreProperties {

	/**
	 * At startup, before Liquibase, restores the latest checkpoint of the run from S3; only into a schema without tables.
	 */
	private boolean enabled;

	private String psqlPath;

}
