package com.cezarykluczynski.stapi.etl.configuration.job.success;

import com.cezarykluczynski.stapi.etl.common.service.step.diff.StepDiff;
import com.cezarykluczynski.stapi.etl.common.service.step.diff.StepDiffProperties;
import com.cezarykluczynski.stapi.etl.common.service.step.diff.StepDiffProvider;
import com.cezarykluczynski.stapi.etl.common.service.step.diff.StepDiffUnavailableException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.batch.core.step.StepExecution;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class PreviousStepSuccessValidator {

	private final StepSuccessParametersProvider stepSuccessParametersProvider;
	private final StepDiffProvider stepDiffProvider;
	private final StepDiffProperties stepDiffProperties;

	public boolean wasSuccessful(StepExecution stepExecution) {
		String stepName = stepExecution.getStepName();
		StepValidation stepValidation = validate(stepExecution);
		if (stepValidation.outcome() == StepValidation.Outcome.PASSED) {
			return true;
		}
		if (stepValidation.outcome() == StepValidation.Outcome.UNAVAILABLE) {
			log.warn("Step {} could not be validated, because there is no diff for it.", stepName);
		}
		if (Boolean.FALSE.equals(stepValidation.addedWithinLimit())) {
			log.info("Added entries for step {} were not matched with the required parameters: {}.", stepName, stepValidation.limits());
		}
		if (Boolean.FALSE.equals(stepValidation.removedWithinLimit())) {
			log.info("Removed entries for step {} were not matched with the required parameters: {}.", stepName, stepValidation.limits());
		}
		if (stopsEtl(stepValidation)) {
			return false;
		}
		log.warn("Step {} did not pass validation, but the ETL continues, as set by etl.diff-logger-after-step.stopOnValidationFailure.", stepName);
		return true;
	}

	/**
	 * Validates the step without logging the result.
	 */
	public StepValidation validate(StepExecution stepExecution) {
		final StepDiff stepDiff;
		try {
			stepDiff = stepDiffProvider.provide(stepExecution);
		} catch (StepDiffUnavailableException e) {
			return StepValidation.notValidated(StepValidation.Outcome.UNAVAILABLE);
		}
		StepSuccessParameters limits = stepSuccessParametersProvider.getStepSuccessParameters(stepExecution.getStepName());
		boolean removedWithinLimit = isWithinLimit(stepDiff.getUniquePreviousNames().size(), stepDiff.getPreviousNamesSize(),
				limits.getMaxEntriesRemoved(), limits.getMaxEntriesRemovedPercentage());
		boolean addedWithinLimit = isWithinLimit(stepDiff.getUniqueCurrentNames().size(), stepDiff.getCurrentNamesSize(),
				limits.getMaxEntriesAdded(), limits.getMaxEntriesAddedPercentage());
		return StepValidation.of(removedWithinLimit, addedWithinLimit, limits);
	}

	/**
	 * @return whether the next step must not run after this validation result
	 */
	public boolean stopsEtl(StepValidation stepValidation) {
		return stepValidation.outcome() != StepValidation.Outcome.PASSED && stepDiffProperties.isStopOnValidationFailure();
	}

	private static boolean isWithinLimit(int uniqueNamesSize, int allNamesSize, Integer maxEntries, Double maxEntriesPercentage) {
		if (maxEntries != null) {
			return maxEntries >= uniqueNamesSize;
		}
		return maxEntriesPercentage == null || maxEntriesPercentage >= 100 * (double) uniqueNamesSize / (double) allNamesSize;
	}

}
