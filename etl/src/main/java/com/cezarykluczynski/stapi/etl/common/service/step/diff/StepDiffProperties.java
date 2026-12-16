package com.cezarykluczynski.stapi.etl.common.service.step.diff;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Data
@ConfigurationProperties(prefix = "etl.diff-logger-after-step")
public class StepDiffProperties {

	private boolean enabled;

	private String previousVersionUrl;

	private String currentVersionUrl;

	/**
	 * Whether a step whose diff exceeds the thresholds from StepSuccessParametersProvider stops the ETL. When false, the
	 * diff and the validation result are still logged, but the next step runs anyway.
	 */
	private boolean stopOnValidationFailure = true;

}
