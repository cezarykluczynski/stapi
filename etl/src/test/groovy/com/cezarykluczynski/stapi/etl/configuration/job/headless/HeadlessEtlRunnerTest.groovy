package com.cezarykluczynski.stapi.etl.configuration.job.headless

import com.cezarykluczynski.stapi.etl.common.backup.BackupAfterStepExecutor
import com.cezarykluczynski.stapi.etl.common.backup.BackupAfterStepProperties
import com.cezarykluczynski.stapi.etl.common.service.step.check.FailedStepRecorder
import com.cezarykluczynski.stapi.etl.common.service.step.check.StepCheckExecutor
import com.cezarykluczynski.stapi.etl.configuration.job.JobBuilder
import com.cezarykluczynski.stapi.etl.configuration.job.StepCreationException
import com.cezarykluczynski.stapi.etl.configuration.job.success.PreviousStepSuccessValidator
import org.springframework.batch.core.BatchStatus
import org.springframework.batch.core.job.Job
import org.springframework.batch.core.job.JobExecution
import org.springframework.batch.core.job.parameters.JobParameters
import org.springframework.batch.core.launch.JobOperator
import org.springframework.batch.core.step.StepExecution
import org.springframework.boot.ApplicationArguments
import spock.lang.Specification

class HeadlessEtlRunnerTest extends Specification {

	static final String STEP_NAME_1 = 'STEP_NAME_1'
	static final String STEP_NAME_2 = 'STEP_NAME_2'

	JobBuilder jobBuilderMock
	JobOperator jobOperatorMock
	BackupAfterStepExecutor backupAfterStepExecutorMock
	BackupAfterStepProperties backupAfterStepProperties
	PreviousStepSuccessValidator previousStepSuccessValidatorMock
	StepCheckExecutor stepCheckExecutorMock
	FailedStepRecorder failedStepRecorderMock
	ApplicationArguments applicationArgumentsMock
	HeadlessEtlProperties headlessEtlProperties

	HeadlessEtlRunner headlessEtlRunner

	void setup() {
		jobBuilderMock = Mock()
		jobOperatorMock = Mock()
		backupAfterStepExecutorMock = Mock()
		backupAfterStepProperties = new BackupAfterStepProperties()
		previousStepSuccessValidatorMock = Mock()
		stepCheckExecutorMock = Mock()
		failedStepRecorderMock = Mock()
		applicationArgumentsMock = Mock()
		headlessEtlProperties = new HeadlessEtlProperties()
		headlessEtlRunner = new HeadlessEtlRunner(jobBuilderMock, jobOperatorMock, backupAfterStepExecutorMock, backupAfterStepProperties,
				previousStepSuccessValidatorMock, stepCheckExecutorMock, failedStepRecorderMock, headlessEtlProperties)
	}

	void "runs steps one by one until none is left, validating and backing up each, then exits with 0"() {
		given:
		Job job1 = Mock()
		Job job2 = Mock()
		JobExecution jobExecution1 = completedJobExecution(1L, STEP_NAME_1)
		JobExecution jobExecution2 = completedJobExecution(2L, STEP_NAME_2)
		StepExecution stepExecution1 = jobExecution1.stepExecutions.first()
		StepExecution stepExecution2 = jobExecution2.stepExecutions.first()
		List<JobParameters> jobParametersList = []

		when:
		headlessEtlRunner.run(applicationArgumentsMock)

		then:
		1 * jobBuilderMock.buildNext() >> job1

		then:
		1 * jobOperatorMock.start(job1, _ as JobParameters) >> { Job job, JobParameters jobParameters ->
			jobParametersList.add(jobParameters)
			jobExecution1
		}

		then:
		1 * previousStepSuccessValidatorMock.wasSuccessful(stepExecution1) >> true

		then:
		1 * stepCheckExecutorMock.execute(stepExecution1) >> true

		then:
		1 * backupAfterStepExecutorMock.execute(stepExecution1) >> true

		then:
		1 * jobBuilderMock.buildNext() >> job2

		then:
		1 * jobOperatorMock.start(job2, _ as JobParameters) >> { Job job, JobParameters jobParameters ->
			jobParametersList.add(jobParameters)
			jobExecution2
		}

		then:
		1 * previousStepSuccessValidatorMock.wasSuccessful(stepExecution2) >> true

		then:
		1 * stepCheckExecutorMock.execute(stepExecution2) >> true

		then:
		1 * backupAfterStepExecutorMock.execute(stepExecution2) >> true

		then:
		1 * jobBuilderMock.buildNext() >> null
		0 * _
		headlessEtlRunner.exitCode == HeadlessEtlRunner.EXIT_CODE_COMPLETED
		jobParametersList == [new JobParameters(), new JobParameters()]
	}

	void "exits with 0 when there is nothing to run"() {
		when:
		headlessEtlRunner.run(applicationArgumentsMock)

		then:
		1 * jobBuilderMock.buildNext() >> null
		0 * _
		headlessEtlRunner.exitCode == HeadlessEtlRunner.EXIT_CODE_COMPLETED
	}

	void "stops without backup or validation when job did not complete, and records why"() {
		given:
		Job job = Mock()
		JobExecution jobExecution = completedJobExecution(1L, STEP_NAME_1)
		jobExecution.status = BatchStatus.FAILED

		when:
		headlessEtlRunner.run(applicationArgumentsMock)

		then:
		1 * jobBuilderMock.buildNext() >> job
		1 * jobOperatorMock.start(job, _ as JobParameters) >> jobExecution
		1 * failedStepRecorderMock.record(jobExecution.stepExecutions.first())
		0 * _
		headlessEtlRunner.exitCode == HeadlessEtlRunner.EXIT_CODE_STEP_FAILED
	}

	void "stops when the next step could not be created, and records why"() {
		given:
		Job job = Mock()
		JobExecution jobExecution = completedJobExecution(1L, STEP_NAME_1)
		StepExecution stepExecution = jobExecution.stepExecutions.first()
		StepCreationException stepCreationException = new StepCreationException(STEP_NAME_2, new IllegalStateException('No pages'))

		when:
		headlessEtlRunner.run(applicationArgumentsMock)

		then:
		1 * jobBuilderMock.buildNext() >> job
		1 * jobOperatorMock.start(job, _ as JobParameters) >> jobExecution
		1 * previousStepSuccessValidatorMock.wasSuccessful(stepExecution) >> true
		1 * stepCheckExecutorMock.execute(stepExecution) >> true
		1 * backupAfterStepExecutorMock.execute(stepExecution) >> true

		then:
		1 * jobBuilderMock.buildNext() >> { throw stepCreationException }
		1 * failedStepRecorderMock.record(STEP_NAME_2, stepCreationException)
		0 * _
		headlessEtlRunner.exitCode == HeadlessEtlRunner.EXIT_CODE_STEP_FAILED
	}

	void "stops when job has no step executions"() {
		given:
		Job job = Mock()
		JobExecution jobExecution = new JobExecution(1L, null, new JobParameters())
		jobExecution.status = BatchStatus.COMPLETED

		when:
		headlessEtlRunner.run(applicationArgumentsMock)

		then:
		1 * jobBuilderMock.buildNext() >> job
		1 * jobOperatorMock.start(job, _ as JobParameters) >> jobExecution
		0 * _
		headlessEtlRunner.exitCode == HeadlessEtlRunner.EXIT_CODE_STEP_FAILED
	}

	void "stops without backup when step did not pass validation, so that it leaves no checkpoint"() {
		given:
		Job job = Mock()
		JobExecution jobExecution = completedJobExecution(1L, STEP_NAME_1)
		StepExecution stepExecution = jobExecution.stepExecutions.first()

		when:
		headlessEtlRunner.run(applicationArgumentsMock)

		then:
		1 * jobBuilderMock.buildNext() >> job
		1 * jobOperatorMock.start(job, _ as JobParameters) >> jobExecution

		then:
		1 * previousStepSuccessValidatorMock.wasSuccessful(stepExecution) >> false
		0 * _
		headlessEtlRunner.exitCode == HeadlessEtlRunner.EXIT_CODE_VALIDATION_FAILED
	}

	void "stops without backup when the check of the step found a problem, so that it leaves no checkpoint"() {
		given:
		Job job = Mock()
		JobExecution jobExecution = completedJobExecution(1L, STEP_NAME_1)
		StepExecution stepExecution = jobExecution.stepExecutions.first()

		when:
		headlessEtlRunner.run(applicationArgumentsMock)

		then:
		1 * jobBuilderMock.buildNext() >> job
		1 * jobOperatorMock.start(job, _ as JobParameters) >> jobExecution

		then:
		1 * previousStepSuccessValidatorMock.wasSuccessful(stepExecution) >> true

		then:
		1 * stepCheckExecutorMock.execute(stepExecution) >> false
		0 * _
		headlessEtlRunner.exitCode == HeadlessEtlRunner.EXIT_CODE_CHECK_FAILED
	}

	void "stops after max steps when steps remain"() {
		given:
		headlessEtlProperties.maxSteps = 1
		Job job1 = Mock()
		Job job2 = Mock()
		JobExecution jobExecution = completedJobExecution(1L, STEP_NAME_1)
		StepExecution stepExecution = jobExecution.stepExecutions.first()

		when:
		headlessEtlRunner.run(applicationArgumentsMock)

		then:
		1 * jobBuilderMock.buildNext() >> job1
		1 * jobOperatorMock.start(job1, _ as JobParameters) >> jobExecution
		1 * backupAfterStepExecutorMock.execute(stepExecution) >> true
		1 * previousStepSuccessValidatorMock.wasSuccessful(stepExecution) >> true
		1 * stepCheckExecutorMock.execute(stepExecution) >> true

		then:
		1 * jobBuilderMock.buildNext() >> job2
		0 * _
		headlessEtlRunner.exitCode == HeadlessEtlRunner.EXIT_CODE_STEPS_REMAINING
	}

	void "exits with 0 when max steps are reached and no steps remain"() {
		given:
		headlessEtlProperties.maxSteps = 1
		Job job = Mock()
		JobExecution jobExecution = completedJobExecution(1L, STEP_NAME_1)
		StepExecution stepExecution = jobExecution.stepExecutions.first()

		when:
		headlessEtlRunner.run(applicationArgumentsMock)

		then:
		1 * jobBuilderMock.buildNext() >> job
		1 * jobOperatorMock.start(job, _ as JobParameters) >> jobExecution
		1 * backupAfterStepExecutorMock.execute(stepExecution) >> true
		1 * previousStepSuccessValidatorMock.wasSuccessful(stepExecution) >> true
		1 * stepCheckExecutorMock.execute(stepExecution) >> true

		then:
		1 * jobBuilderMock.buildNext() >> null
		0 * _
		headlessEtlRunner.exitCode == HeadlessEtlRunner.EXIT_CODE_COMPLETED
	}

	private static JobExecution completedJobExecution(Long id, String stepName) {
		JobExecution jobExecution = new JobExecution(id, null, new JobParameters())
		jobExecution.status = BatchStatus.COMPLETED
		jobExecution.addStepExecutions([new StepExecution(id, stepName, jobExecution)])
		jobExecution
	}

	void "stops with exit code 5 when backup failed and fail-on-error is set"() {
		given:
		backupAfterStepProperties.failOnError = true
		Job job = Mock()
		JobExecution jobExecution = completedJobExecution(1L, STEP_NAME_1)
		StepExecution stepExecution = jobExecution.stepExecutions.first()

		when:
		headlessEtlRunner.run(applicationArgumentsMock)

		then:
		1 * jobBuilderMock.buildNext() >> job
		1 * jobOperatorMock.start(job, _ as JobParameters) >> jobExecution

		then:
		1 * previousStepSuccessValidatorMock.wasSuccessful(stepExecution) >> true

		then:
		1 * stepCheckExecutorMock.execute(stepExecution) >> true

		then:
		1 * backupAfterStepExecutorMock.execute(stepExecution) >> false
		0 * _
		headlessEtlRunner.exitCode == HeadlessEtlRunner.EXIT_CODE_BACKUP_FAILED
	}

	void "continues when backup failed and fail-on-error is not set"() {
		given:
		Job job = Mock()
		JobExecution jobExecution = completedJobExecution(1L, STEP_NAME_1)
		StepExecution stepExecution = jobExecution.stepExecutions.first()

		when:
		headlessEtlRunner.run(applicationArgumentsMock)

		then:
		1 * jobBuilderMock.buildNext() >> job
		1 * jobOperatorMock.start(job, _ as JobParameters) >> jobExecution

		then:
		1 * previousStepSuccessValidatorMock.wasSuccessful(stepExecution) >> true

		then:
		1 * stepCheckExecutorMock.execute(stepExecution) >> true

		then:
		1 * backupAfterStepExecutorMock.execute(stepExecution) >> false

		then:
		1 * jobBuilderMock.buildNext() >> null
		0 * _
		headlessEtlRunner.exitCode == HeadlessEtlRunner.EXIT_CODE_COMPLETED
	}

}
