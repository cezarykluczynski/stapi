package com.cezarykluczynski.stapi.etl.configuration.job.success

import com.cezarykluczynski.stapi.etl.common.service.step.diff.StepDiff
import com.cezarykluczynski.stapi.etl.common.service.step.diff.StepDiffProperties
import com.cezarykluczynski.stapi.etl.common.service.step.diff.StepDiffProvider
import com.cezarykluczynski.stapi.etl.common.service.step.diff.StepDiffUnavailableException
import com.google.common.collect.Lists
import org.springframework.batch.core.step.StepExecution
import spock.lang.Specification
import spock.lang.Unroll

class PreviousStepSuccessValidatorTest extends Specification {

	static final String STEP_NAME = 'STEP_NAME'

	private StepSuccessParametersProvider stepSuccessParametersProviderMock
	private StepDiffProvider stepDiffProviderMock
	private StepDiffProperties stepDiffProperties
	private PreviousStepSuccessValidator previousStepSuccessValidator

	void setup() {
		stepSuccessParametersProviderMock = Mock()
		stepDiffProviderMock = Mock()
		stepDiffProperties = new StepDiffProperties()
		previousStepSuccessValidator = new PreviousStepSuccessValidator(stepSuccessParametersProviderMock, stepDiffProviderMock, stepDiffProperties)
	}

	@Unroll('when step has diff #stepDiff and parameters #stepSuccessParameters, #result is returned')
	void "returns results of step success validation"() {
		given:
		StepExecution stepExecution = new StepExecution(STEP_NAME, null)
		stepDiffProviderMock.provide(stepExecution) >> stepDiff
		stepSuccessParametersProviderMock.getStepSuccessParameters(STEP_NAME) >> stepSuccessParameters

		expect:
		previousStepSuccessValidator.wasSuccessful(stepExecution) == result

		where:
		stepDiff                   | stepSuccessParameters                | result
		stepDiffOf(2, 5, 100, 103) | parametersOf(1, null, 4, null)       | false
		stepDiffOf(2, 5, 100, 103) | parametersOf(1, null, 5, null)       | false
		stepDiffOf(2, 5, 100, 103) | parametersOf(1, null, 6, null)       | false
		stepDiffOf(2, 5, 100, 103) | parametersOf(2, null, 4, null)       | false
		stepDiffOf(2, 5, 100, 103) | parametersOf(3, null, 4, null)       | false
		stepDiffOf(2, 5, 100, 103) | parametersOf(2, null, 5, null)       | true
		stepDiffOf(2, 5, 100, 103) | parametersOf(3, null, 6, null)       | true
		stepDiffOf(2, 5, 100, 103) | parametersOf(1, null, 4, null)       | false
		stepDiffOf(2, 5, 100, 103) | parametersOf(1, null, 5, null)       | false
		stepDiffOf(2, 5, 100, 103) | parametersOf(1, null, 6, null)       | false
		stepDiffOf(2, 5, 100, 103) | parametersOf(2, null, 4, null)       | false
		stepDiffOf(2, 5, 100, 103) | parametersOf(3, null, 4, null)       | false
		stepDiffOf(2, 5, 100, 103) | parametersOf(2, null, 5, null)       | true
		stepDiffOf(2, 5, 100, 103) | parametersOf(3, null, 6, null)       | true
		stepDiffOf(2, 5, 100, 103) | parametersOf(2, 0, 5, 0)             | true
		stepDiffOf(2, 5, 100, 103) | parametersOf(3, 0, 6, 0)             | true
		stepDiffOf(2, 5, 100, 103) | parametersOf(null, 1, null, 4)       | false
		stepDiffOf(2, 5, 100, 103) | parametersOf(null, 1, null, 5)       | false
		stepDiffOf(2, 5, 100, 103) | parametersOf(null, 1, null, 6)       | false
		stepDiffOf(2, 5, 100, 103) | parametersOf(null, 2, null, 4)       | false
		stepDiffOf(2, 5, 100, 103) | parametersOf(null, 3, null, 4)       | false
		stepDiffOf(2, 5, 100, 103) | parametersOf(null, 2, null, 5)       | true
		stepDiffOf(2, 5, 100, 103) | parametersOf(null, 3, null, 6)       | true
		stepDiffOf(2, 5, 100, 103) | parametersOf(null, 1, null, 4)       | false
		stepDiffOf(2, 5, 100, 103) | parametersOf(null, 1, null, 5)       | false
		stepDiffOf(2, 5, 100, 103) | parametersOf(null, 1, null, 6)       | false
		stepDiffOf(2, 5, 100, 103) | parametersOf(null, 2, null, 4)       | false
		stepDiffOf(2, 5, 100, 103) | parametersOf(null, 3, null, 4)       | false
		stepDiffOf(2, 5, 100, 103) | parametersOf(null, 2, null, 5)       | true
		stepDiffOf(2, 5, 100, 103) | parametersOf(null, 3, null, 6)       | true
		stepDiffOf(2, 5, 100, 103) | parametersOf(null, 2, null, 5)       | true
		stepDiffOf(2, 5, 100, 103) | parametersOf(null, 3, null, 6)       | true
		stepDiffOf(2, 5, 100, 103) | parametersOf(null, null, null, null) | true
	}

	void "considers step that did not pass validation successful when it should not stop the ETL"() {
		given:
		StepExecution stepExecution = new StepExecution(STEP_NAME, null)
		stepDiffProperties.stopOnValidationFailure = false

		when:
		boolean result = previousStepSuccessValidator.wasSuccessful(stepExecution)

		then:
		1 * stepDiffProviderMock.provide(stepExecution) >> stepDiffOf(2, 5, 100, 103)
		1 * stepSuccessParametersProviderMock.getStepSuccessParameters(STEP_NAME) >> parametersOf(1, null, 4, null)
		0 * _
		result
	}

	void "returns validation result with limits"() {
		given:
		StepExecution stepExecution = new StepExecution(STEP_NAME, null)
		StepSuccessParameters limits = parametersOf(2, null, 4, null)

		when:
		StepValidation stepValidation = previousStepSuccessValidator.validate(stepExecution)

		then:
		1 * stepDiffProviderMock.provide(stepExecution) >> stepDiffOf(2, 5, 100, 103)
		1 * stepSuccessParametersProviderMock.getStepSuccessParameters(STEP_NAME) >> limits
		0 * _
		stepValidation == new StepValidation(StepValidation.Outcome.FAILED, true, false, limits)
	}

	void "handles unavailable diff like a failed validation, instead of throwing"() {
		given:
		StepExecution stepExecution = new StepExecution(STEP_NAME, null)
		stepDiffProperties.stopOnValidationFailure = stopOnValidationFailure

		when:
		boolean result = previousStepSuccessValidator.wasSuccessful(stepExecution)

		then:
		1 * stepDiffProviderMock.provide(stepExecution) >> { throw new StepDiffUnavailableException() }
		0 * _
		result == !stopOnValidationFailure

		where:
		stopOnValidationFailure << [true, false]
	}

	void "stops the ETL only when step was not validated successfully and it is configured so"() {
		given:
		stepDiffProperties.stopOnValidationFailure = stopOnValidationFailure

		expect:
		previousStepSuccessValidator.stopsEtl(new StepValidation(outcome, null, null, null)) == result

		where:
		outcome                            | stopOnValidationFailure | result
		StepValidation.Outcome.PASSED      | true                    | false
		StepValidation.Outcome.FAILED      | true                    | true
		StepValidation.Outcome.FAILED      | false                   | false
		StepValidation.Outcome.UNAVAILABLE | true                    | true
		StepValidation.Outcome.UNAVAILABLE | false                   | false
	}

	private static StepDiff stepDiffOf(int uniquePreviousNamesSize, int uniqueCurrentNamesSize, int previousNamesSize, int currentNamesSize) {
		new StepDiff(STEP_NAME, listOfSize(uniquePreviousNamesSize), listOfSize(uniqueCurrentNamesSize), previousNamesSize, currentNamesSize)
	}

	private static StepSuccessParameters parametersOf(Integer maxEntriesRemoved, Double maxEntriesRemovedPercentage, Integer maxEntriesAdded,
			Double maxEntriesAddedPercentage) {
		StepSuccessParameters.builder()
				.maxEntriesRemoved(maxEntriesRemoved)
				.maxEntriesRemovedPercentage(maxEntriesRemovedPercentage)
				.maxEntriesAdded(maxEntriesAdded)
				.maxEntriesAddedPercentage(maxEntriesAddedPercentage)
				.build()
	}

	private static List<String> listOfSize(int size) {
		List<String> list = Lists.newArrayList()
		for (int i = 0; i < size; i++) {
			list.add UUID.randomUUID().toString()
		}
		list
	}

}
