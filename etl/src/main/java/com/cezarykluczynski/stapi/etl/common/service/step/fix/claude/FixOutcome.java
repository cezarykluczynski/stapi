package com.cezarykluczynski.stapi.etl.common.service.step.fix.claude;

import com.cezarykluczynski.stapi.etl.common.service.step.fix.proof.FixProof;

/**
 * @param fixSubmission the change that was proven, null when there is none
 * @param reason why there is no change, null when there is one
 * @param cost USD
 */
public record FixOutcome(FixSubmission fixSubmission, FixProof fixProof, String reason, int requests, double cost) {

	public static FixOutcome ofReason(String reason, int requests, double cost) {
		return new FixOutcome(null, null, reason, requests, cost);
	}

}
