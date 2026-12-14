package com.cezarykluczynski.stapi.etl.common.backup

import com.cezarykluczynski.stapi.etl.configuration.job.AsyncAfterJobExecutor
import com.cezarykluczynski.stapi.etl.configuration.job.headless.HeadlessEtlProperties
import org.springframework.batch.core.ExitStatus
import org.springframework.batch.core.job.JobExecution
import org.springframework.batch.core.job.parameters.JobParameters
import org.springframework.batch.core.step.StepExecution
import spock.lang.Specification

class AfterLatestStepJobExecutionListenerTest extends Specification {

	static final Long JOB_ID = 11L
	static final Long STEP_ID_1 = 21L
	static final Long STEP_ID_2 = 22L
	static final String STEP_NAME_1 = 'STEP_NAME_1'
	static final String STEP_NAME_2 = 'STEP_NAME_2'

	AsyncAfterJobExecutor asyncAfterJobExecutorMock

	HeadlessEtlProperties headlessEtlProperties

	AfterLatestStepJobExecutionListener afterLatestStepJobExecutionListener

	void setup() {
		asyncAfterJobExecutorMock = Mock()
		headlessEtlProperties = new HeadlessEtlProperties()
		afterLatestStepJobExecutionListener = new AfterLatestStepJobExecutionListener(asyncAfterJobExecutorMock, headlessEtlProperties)
	}

	void "executes step for latest step"() {
		given:
		JobExecution jobExecution = new JobExecution(JOB_ID, null, new JobParameters())
		StepExecution stepExecution1 = new StepExecution(STEP_ID_1, STEP_NAME_1, jobExecution)
		StepExecution stepExecution2 = new StepExecution(STEP_ID_2, STEP_NAME_2, jobExecution)
		stepExecution1.setExitStatus(ExitStatus.COMPLETED)
		stepExecution2.setExitStatus(ExitStatus.COMPLETED)
		jobExecution.addStepExecutions([stepExecution1, stepExecution2])

		when:
		afterLatestStepJobExecutionListener.afterJob(jobExecution)

		then:
		1 * asyncAfterJobExecutorMock.execute(stepExecution2)
		0 * _
	}

	void "does nothing for an empty execution"() {
		given:
		JobExecution jobExecution = new JobExecution(JOB_ID, null, new JobParameters())

		when:
		afterLatestStepJobExecutionListener.afterJob(jobExecution)

		then:
		0 * _
	}

	void "does nothing in headless mode, where HeadlessEtlRunner continues the job"() {
		given:
		headlessEtlProperties.enabled = true
		JobExecution jobExecution = new JobExecution(JOB_ID, null, new JobParameters())
		StepExecution stepExecution = new StepExecution(STEP_ID_1, STEP_NAME_1, jobExecution)
		stepExecution.setExitStatus(ExitStatus.COMPLETED)
		jobExecution.addStepExecutions([stepExecution])

		when:
		afterLatestStepJobExecutionListener.afterJob(jobExecution)

		then:
		0 * _
	}

}
