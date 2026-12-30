package com.cezarykluczynski.stapi.etl.common.service.step.fix

import com.cezarykluczynski.stapi.etl.common.service.step.check.StepCheckResult
import com.cezarykluczynski.stapi.etl.common.service.step.check.StepCheckStore
import com.cezarykluczynski.stapi.etl.common.service.step.check.compare.DifferenceGrouper
import com.cezarykluczynski.stapi.etl.common.service.step.check.log.NewLogMessagesFinder
import com.cezarykluczynski.stapi.etl.common.service.step.check.snapshot.ReleaseSnapshotProvider
import com.cezarykluczynski.stapi.etl.configuration.job.properties.StepProperties
import com.cezarykluczynski.stapi.etl.configuration.job.properties.StepToStepPropertiesProvider
import tools.jackson.databind.json.JsonMapper

class FixTaskFactoryTest extends AbstractFixTaskTest {

	JsonMapper jsonMapper = JsonMapper.builder().build()
	StepToStepPropertiesProvider stepToStepPropertiesProvider = Stub()
	StepCheckStore stepCheckStoreMock = Mock()
	NewLogMessagesFinder newLogMessagesFinderMock = Mock()
	ReleaseSnapshotProvider releaseSnapshotProviderMock = Mock()
	FixTaskFactory fixTaskFactory = new FixTaskFactory(stepToStepPropertiesProvider, stepCheckStoreMock, new DifferenceGrouper(),
			newLogMessagesFinderMock, releaseSnapshotProviderMock, jsonMapper)

	void setup() {
		stepToStepPropertiesProvider.provide() >> [CREATE_BOOKS: new StepProperties(order: 25), CREATE_MAGAZINES: new StepProperties(order: 28),
				CREATE_LITERATURE: new StepProperties(order: 29)]
	}

	void "finds the check that stopped the run, with the same groups as in its report"() {
		given:
		StepCheckResult check = createCheck([LOST, EDITED])

		when:
		FixTask fixTask = fixTaskFactory.create()

		then:
		1 * stepCheckStoreMock.find('step_29_CREATE_LITERATURE.check.json') >> Optional.empty()
		1 * stepCheckStoreMock.find('step_28_CREATE_MAGAZINES.check.json') >> Optional.of(jsonMapper.writeValueAsBytes(check))
		1 * releaseSnapshotProviderMock.provideVersion() >> '2026-12'
		1 * newLogMessagesFinderMock.find(28, 'CREATE_MAGAZINES', '2026-12', [:]) >> [LOG_MESSAGE]
		0 * _
		fixTask.check() == check
		fixTask.findDifferences([] as Set) == [LOST]
		fixTask.findLogMessages([] as Set) == [LOG_MESSAGE]
		fixTask.stepInvestigation().stepCount() == 3
	}

	void "needs a check that stopped the run"() {
		when:
		fixTaskFactory.create()

		then:
		_ * stepCheckStoreMock.find(_ as String) >> { String name ->
			name.contains('LITERATURE') ? Optional.of(jsonMapper.writeValueAsBytes(
					new StepCheckResult(1, 'CREATE_LITERATURE', 29, false, null, null, [], 0, [:], 0, 0))) : Optional.empty()
		}
		0 * _
		thrown(IllegalStateException)
	}

}
