package com.cezarykluczynski.stapi.etl.common.service.step.check

import com.cezarykluczynski.stapi.etl.common.service.step.check.log.StepLogCollector
import com.cezarykluczynski.stapi.etl.configuration.job.properties.StepProperties
import com.cezarykluczynski.stapi.etl.configuration.job.properties.StepToStepPropertiesProvider
import org.springframework.batch.core.BatchStatus
import org.springframework.batch.core.job.JobExecution
import org.springframework.batch.core.job.parameters.JobParameters
import org.springframework.batch.core.step.StepExecution
import spock.lang.Specification
import tools.jackson.databind.json.JsonMapper

class FailedStepRecorderTest extends Specification {

	static final String STEP_NAME = 'CREATE_STAFF'
	static final String CHECK = 'step_05_CREATE_STAFF.check.json'

	JsonMapper jsonMapper = JsonMapper.builder().build()
	StepCheckProperties stepCheckProperties = new StepCheckProperties(enabled: true)
	StepToStepPropertiesProvider stepToStepPropertiesProvider = Stub()
	StepLogCollector stepLogCollectorMock = Mock()
	StepCheckStore stepCheckStoreMock = Mock()
	StepExecution stepExecution = new StepExecution(1L, STEP_NAME, new JobExecution(1L, null, new JobParameters()))
	FailedStepRecorder failedStepRecorder = new FailedStepRecorder(stepCheckProperties, stepToStepPropertiesProvider, stepLogCollectorMock,
			stepCheckStoreMock, jsonMapper)

	void setup() {
		stepToStepPropertiesProvider.provide() >> [(STEP_NAME): new StepProperties(order: 5)]
	}

	void "saves the error with its cause first, for the correction and for people"() {
		given:
		StepCheckResult stepCheckResult = null
		String text = null
		stepExecution.addFailureException(new IllegalStateException('Page Foo failed', new NumberFormatException('For input string: "x"')))

		when:
		failedStepRecorder.record(stepExecution)

		then:
		1 * stepLogCollectorMock.patterns >> ['ERROR A: #': 1]
		1 * stepCheckStoreMock.save(CHECK, _ as byte[]) >> { String name, byte[] content ->
			stepCheckResult = jsonMapper.readValue(content, StepCheckResult)
		}
		1 * stepCheckStoreMock.save('problem.txt', _ as byte[]) >> { String name, byte[] content ->
			text = new String(content, 'UTF-8').normalize()
		}
		0 * _
		stepCheckResult.stepFailed()
		stepCheckResult.stepOrder() == 5
		stepCheckResult.logPatterns() == ['ERROR A: #': 1]
		stepCheckResult.failure().startsWith('java.lang.NumberFormatException: For input string: "x"\n')
		stepCheckResult.failure().contains('java.lang.IllegalStateException: Page Foo failed')
		stepCheckResult.failure().readLines().size() <= 80
		text.startsWith('Step 5, CREATE_STAFF, failed:\n\njava.lang.NumberFormatException: For input string: "x"\n')
		text.readLines().size() == 14
	}

	void "saves the error of a step that could not be created"() {
		given:
		Throwable throwable = new IllegalStateException('Step could not be created', new IllegalArgumentException('Expected pages in category Foo'))

		when:
		failedStepRecorder.record(STEP_NAME, throwable)

		then:
		1 * stepLogCollectorMock.patterns >> [:]
		1 * stepCheckStoreMock.save(CHECK, _ as byte[]) >> { String name, byte[] content ->
			assert jsonMapper.readValue(content, StepCheckResult).stepFailed()
		}
		1 * stepCheckStoreMock.save('problem.txt', _ as byte[]) >> { String name, byte[] content ->
			assert new String(content, 'UTF-8').normalize()
					.startsWith('Step 5, CREATE_STAFF, failed:\n\njava.lang.IllegalArgumentException: Expected pages in category Foo\n')
		}
		0 * _
	}

	void "saves the status when there is no exception"() {
		given:
		stepExecution.status = BatchStatus.STOPPED

		when:
		failedStepRecorder.record(stepExecution)

		then:
		1 * stepLogCollectorMock.patterns >> [:]
		1 * stepCheckStoreMock.save(CHECK, _ as byte[])
		1 * stepCheckStoreMock.save('problem.txt', _ as byte[]) >> { String name, byte[] content ->
			assert new String(content, 'UTF-8').contains('Status STOPPED without an exception.')
		}
		0 * _
	}

	void "does not throw when it cannot save"() {
		when:
		failedStepRecorder.record(stepExecution)

		then:
		1 * stepLogCollectorMock.patterns >> [:]
		1 * stepCheckStoreMock.save(CHECK, _ as byte[]) >> { throw new IllegalStateException('No bucket') }
		0 * _
		noExceptionThrown()
	}

	void "does nothing without checks"() {
		given:
		stepCheckProperties.enabled = false

		when:
		failedStepRecorder.record(stepExecution)

		then:
		0 * _
	}

}
