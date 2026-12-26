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

}
