package com.cezarykluczynski.stapi.etl.common.service.step.fix;

import org.apache.commons.lang3.StringUtils;

/**
 * Saved as latest.json, a short summary for the state machine that runs the ETL, see terraform/state-machine.tf.
 *
 * @param fix folder of the correction, STEP/NUMBER
 * @param title null when there is no change
 * @param reason why there is no change, null when there is one
 */
record LatestFix(String fix, boolean successful, String title, String reason) {

	private static final int MAX_LENGTH = 2000;

	LatestFix {
		title = StringUtils.abbreviate(title, MAX_LENGTH);
		reason = StringUtils.abbreviate(reason, MAX_LENGTH);
	}

}
