package com.cezarykluczynski.stapi.etl.common.checkpoint;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Data
@ConfigurationProperties(prefix = "etl.checkpoint")
public class CheckpointProperties {

	/**
	 * Identifies one ETL run, like 2026-12; the checkpoints of a run are stored under it. When empty, the current month is used
	 * (yyyy-MM). A run resumed in the next month needs it set explicitly, otherwise its checkpoints are not found.
	 */
	private String runId;

}
