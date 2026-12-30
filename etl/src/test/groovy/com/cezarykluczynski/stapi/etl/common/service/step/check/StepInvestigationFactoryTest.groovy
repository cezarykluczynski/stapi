package com.cezarykluczynski.stapi.etl.common.service.step.check

import com.cezarykluczynski.stapi.etl.common.service.step.check.compare.Difference
import com.cezarykluczynski.stapi.etl.common.service.step.check.compare.DifferenceGroup
import com.cezarykluczynski.stapi.etl.common.service.step.check.compare.DifferenceGrouper
import com.cezarykluczynski.stapi.etl.common.service.step.check.compare.DifferenceKind
import com.cezarykluczynski.stapi.etl.common.service.step.check.difference.StepDifferences
import com.cezarykluczynski.stapi.etl.common.service.step.check.investigation.StepInvestigation
import com.cezarykluczynski.stapi.etl.common.service.step.check.log.NewLogMessagesFinder
import com.cezarykluczynski.stapi.etl.common.service.step.check.log.StepLogCollector
import com.cezarykluczynski.stapi.etl.common.service.step.check.snapshot.EntityType
import com.cezarykluczynski.stapi.etl.common.service.step.check.tool.GitRepository
import com.cezarykluczynski.stapi.etl.configuration.job.properties.StepProperties
import com.cezarykluczynski.stapi.etl.configuration.job.properties.StepToStepPropertiesProvider
import com.cezarykluczynski.stapi.etl.configuration.job.success.PreviousStepSuccessValidator
import com.cezarykluczynski.stapi.etl.configuration.job.success.StepValidation
import org.springframework.batch.core.step.StepExecution
import spock.lang.Specification
import tools.jackson.databind.json.JsonMapper

import java.time.LocalDate

class StepInvestigationFactoryTest extends Specification {

	static final String STEP_NAME = 'CREATE_STAFF'
	static final String REPORT_NAME = 'step_05_CREATE_STAFF.json'

	StepToStepPropertiesProvider stepToStepPropertiesProviderStub
	DifferenceGrouper differenceGrouperMock
	NewLogMessagesFinder newLogMessagesFinderMock
	StepLogCollector stepLogCollectorMock
	PreviousStepSuccessValidator previousStepSuccessValidatorMock
	GitRepository gitRepositoryMock
	StepCheckStore stepCheckStoreMock
	StepInvestigationFactory stepInvestigationFactory

	StepExecution stepExecution
	Difference difference
	DifferenceGroup differenceGroup
	StepInvestigation.LogMessage logMessage

	void setup() {
		stepToStepPropertiesProviderStub = Stub(StepToStepPropertiesProvider) {
			provide() >> [CREATE_SEASONS: new StepProperties(order: 4), CREATE_STAFF: new StepProperties(order: 5)]
		}
		differenceGrouperMock = Mock()
		newLogMessagesFinderMock = Mock()
		stepLogCollectorMock = Mock()
		previousStepSuccessValidatorMock = Mock()
		gitRepositoryMock = Mock()
		stepCheckStoreMock = Mock()
		stepInvestigationFactory = new StepInvestigationFactory(stepToStepPropertiesProviderStub, differenceGrouperMock, newLogMessagesFinderMock,
				stepLogCollectorMock, previousStepSuccessValidatorMock, gitRepositoryMock, stepCheckStoreMock, JsonMapper.builder().build())
		stepExecution = Stub(StepExecution) {
			getStepName() >> STEP_NAME
			getReadCount() >> 20
			getWriteCount() >> 18
		}
		difference = new Difference(EntityType.STAFF, 'ST1', 'Name', 'gender', DifferenceKind.VALUE_CHANGED, 'M', 'F', null)
		differenceGroup = new DifferenceGroup('D1', EntityType.STAFF, 'gender', DifferenceKind.VALUE_CHANGED, null, [difference])
		logMessage = new StepInvestigation.LogMessage('L1', 'WARN', 2, 0, 'A: #')
	}

	void "creates investigation, with the day of the previous run and the result of validation"() {
		when:
		StepInvestigation stepInvestigation = stepInvestigationFactory.create(stepExecution, 'CREATE_SEASONS', '2026-12',
				new StepDifferences([difference], 7, 19, [:]))

		then:
		1 * gitRepositoryMock.readCommit() >> 'abc1234'
		1 * stepCheckStoreMock.findInPreviousRun('2026-12', REPORT_NAME) >> Optional.of('{"startedAt": "2026-12-18T23:30:00.5Z"}'.bytes)
		1 * previousStepSuccessValidatorMock.validate(stepExecution) >> new StepValidation(StepValidation.Outcome.FAILED, true, false, null)
		1 * differenceGrouperMock.group([difference]) >> [differenceGroup]
		1 * stepLogCollectorMock.patterns >> ['WARN A: #': 2]
		1 * newLogMessagesFinderMock.find(5, STEP_NAME, '2026-12', ['WARN A: #': 2]) >> [logMessage]
		1 * stepLogCollectorMock.lines >> ['line']
		0 * _
		stepInvestigation == new StepInvestigation(STEP_NAME, 5, 2, 'CREATE_SEASONS', 'abc1234', '2026-12', LocalDate.of(2026, 12, 18), 20, 18, 19,
				'FAILED, removed names within limit: true, added names within limit: false', [differenceGroup], 7, [logMessage], ['line'])
	}

	void "takes the first day of the month of the release when the previous run is not known"() {
		when:
		StepInvestigation stepInvestigation = stepInvestigationFactory.create(stepExecution, STEP_NAME, '2026-12', new StepDifferences([], 0, null, [:]))

		then:
		1 * gitRepositoryMock.readCommit() >> 'abc1234'
		1 * stepCheckStoreMock.findInPreviousRun('2026-12', REPORT_NAME) >> Optional.empty()
		1 * previousStepSuccessValidatorMock.validate(stepExecution) >> StepValidation.notValidated(StepValidation.Outcome.UNAVAILABLE)
		1 * differenceGrouperMock.group([]) >> []
		1 * stepLogCollectorMock.patterns >> [:]
		1 * newLogMessagesFinderMock.find(5, STEP_NAME, '2026-12', [:]) >> []
		1 * stepLogCollectorMock.lines >> []
		0 * _
		stepInvestigation.releaseDate() == LocalDate.of(2026, 12, 1)
		stepInvestigation.validationOutcome() == 'UNAVAILABLE'
	}

}
