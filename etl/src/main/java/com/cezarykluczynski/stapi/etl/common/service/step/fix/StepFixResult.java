package com.cezarykluczynski.stapi.etl.common.service.step.fix;

import com.cezarykluczynski.stapi.etl.common.service.step.check.compare.Difference;
import com.cezarykluczynski.stapi.etl.common.service.step.fix.claude.FixSubmission;

import java.util.List;

/**
 * Saved as fix.json, next to fix.patch when there is a change; the pull request is written from it, so nothing in it may be private.
 *
 * @param successful whether there is a proven change
 * @param reason why there is no change, null when there is one
 * @param commit the one that was corrected
 */
public record StepFixResult(int formatVersion, String stepName, int stepOrder, boolean successful, String reason, String commit, String title,
		String description, List<FixSubmission.NotCorrected> notCorrected, List<String> changedFiles, Proof proof, int requests, double cost) {

	public static final int FORMAT_VERSION = 1;

	public StepFixResult {
		notCorrected = List.copyOf(notCorrected);
		changedFiles = List.copyOf(changedFiles);
	}

	/**
	 * @param stepFailed whether the step failed without the change; then there was nothing to compare with, and otherChanges are all new
	 *                   differences to the release
	 */
	public record Proof(boolean stepFailed, String firstStep, int correctedCount, List<Difference> otherChanges, List<Difference> otherCorrections) {

		public Proof {
			otherChanges = List.copyOf(otherChanges);
			otherCorrections = List.copyOf(otherCorrections);
		}

	}

}
