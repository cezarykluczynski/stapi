package com.cezarykluczynski.stapi.etl.common.service.step.fix

class FixTaskTest extends AbstractFixTaskTest {

	void "finds what a change in the code would correct"() {
		given:
		FixTask fixTask = createFixTask()

		expect:
		fixTask.findCorrectable()*.explanation() == ['Lost']
		fixTask.findDifferences([] as Set) == [LOST]
		fixTask.findLogMessages([] as Set) == [LOG_MESSAGE]
		fixTask.findDifferences(['D1'] as Set) == []
		fixTask.findLogMessages(['L1'] as Set) == []
	}

	void "has no findings when the step failed"() {
		given:
		FixTask fixTask = createFixTaskOfFailedStep()

		expect:
		fixTask.stepFailed()
		!createFixTask().stepFailed()
		fixTask.findCorrectable() == []
		fixTask.findDifferences([] as Set) == []
		fixTask.findLogMessages([] as Set) == []
	}

}
