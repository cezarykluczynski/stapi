package com.cezarykluczynski.stapi.etl.configuration.job.success;

/**
 * Result of comparing a step's diff with the limits from StepSuccessParametersProvider.
 *
 * @param removedWithinLimit null when the step was not validated
 * @param addedWithinLimit null when the step was not validated
 * @param limits null when the step was not validated
 */
public record StepValidation(Outcome outcome, Boolean removedWithinLimit, Boolean addedWithinLimit, StepSuccessParameters limits) {

	static StepValidation of(boolean removedWithinLimit, boolean addedWithinLimit, StepSuccessParameters limits) {
		return new StepValidation(removedWithinLimit && addedWithinLimit ? Outcome.PASSED : Outcome.FAILED, removedWithinLimit, addedWithinLimit,
				limits);
	}

	public static StepValidation notValidated(Outcome outcome) {
		return new StepValidation(outcome, null, null, null);
	}

	public enum Outcome {

		PASSED,

		FAILED,

		/** There was no diff to validate, because one of the compared APIs could not be read. */
		UNAVAILABLE,

		/** The step did not complete, so its entities were not validated. */
		NOT_RUN

	}

}
