package com.cezarykluczynski.stapi.etl.common.service.step.report;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Data
@ConfigurationProperties(prefix = "etl.step-report")
public class StepReportProperties {

	/**
	 * Whether a JSON report is written after each step, in addition to what is logged.
	 */
	private boolean enabled;

	/**
	 * Directory the reports are written to. Optional when checkpoints in S3 are enabled, as reports are then uploaded next to
	 * them.
	 */
	private String directory;

}
