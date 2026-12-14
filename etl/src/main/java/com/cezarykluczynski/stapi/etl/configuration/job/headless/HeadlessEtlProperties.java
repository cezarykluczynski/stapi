package com.cezarykluczynski.stapi.etl.configuration.job.headless;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Data
@ConfigurationProperties(prefix = "etl.headless")
public class HeadlessEtlProperties {

	private boolean enabled;

	/**
	 * How many steps to run before exiting; empty means no limit.
	 */
	private Integer maxSteps;

}
