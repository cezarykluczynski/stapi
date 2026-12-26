package com.cezarykluczynski.stapi.etl.common.service.step.fix

import org.springframework.boot.ApplicationArguments
import spock.lang.Specification

class StepFixRunnerTest extends Specification {

	void "exit code tells whether there is a change"() {
		given:
		StepFixExecutor stepFixExecutorMock = Mock()
		StepFixRunner stepFixRunner = new StepFixRunner(stepFixExecutorMock)

		expect:
		stepFixRunner.exitCode == 7

		when:
		stepFixRunner.run(Stub(ApplicationArguments))

		then:
		1 * stepFixExecutorMock.execute() >> successful
		0 * _
		stepFixRunner.exitCode == exitCode

		where:
		successful | exitCode
		true       | 0
		false      | 7
	}

}
