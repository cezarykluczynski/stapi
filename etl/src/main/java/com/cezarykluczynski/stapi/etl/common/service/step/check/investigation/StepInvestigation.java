package com.cezarykluczynski.stapi.etl.common.service.step.check.investigation;

import com.cezarykluczynski.stapi.etl.common.service.step.check.compare.DifferenceGroup;

import java.time.LocalDate;
import java.util.List;

/**
 * What is known about a finished step before Claude investigates it.
 *
 * @param firstStepOfProcess name of the first step that ran in this process; steps can depend on what ran before them
 * @param releaseDate day on which the release was made from the wikis
 * @param releaseCount number of records of the step's entity type in the release, null for steps that only link records
 * @param setAsideCount differences that need no work: made by later steps, or reported by the checks of earlier ones
 * @param log all lines logged in this process
 */
public record StepInvestigation(String stepName, int stepOrder, int stepCount, String firstStepOfProcess, String commit, String releaseVersion,
		LocalDate releaseDate, long readCount, long writeCount, Integer releaseCount, String validationOutcome,
		List<DifferenceGroup> differenceGroups, int setAsideCount, List<LogMessage> logMessages, List<String> log) {

	public StepInvestigation {
		differenceGroups = List.copyOf(differenceGroups);
		logMessages = List.copyOf(logMessages);
		log = List.copyOf(log);
	}

	public StepInvestigation withLog(List<String> newLog) {
		return new StepInvestigation(stepName, stepOrder, stepCount, firstStepOfProcess, commit, releaseVersion, releaseDate, readCount, writeCount,
				releaseCount, validationOutcome, differenceGroups, setAsideCount, logMessages, newLog);
	}

	/**
	 * Warning or error that the previous run did not have, or had much less often.
	 *
	 * @param id short name for reports, like L1
	 */
	public record LogMessage(String id, String level, int count, int previousCount, String message) {
	}

}
