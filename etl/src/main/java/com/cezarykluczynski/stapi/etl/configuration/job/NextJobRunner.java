package com.cezarykluczynski.stapi.etl.configuration.job;

import com.cezarykluczynski.stapi.etl.configuration.job.success.PreviousStepSuccessValidator;
import lombok.RequiredArgsConstructor;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import org.springframework.batch.core.ExitStatus;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.job.parameters.JobParameters;
import org.springframework.batch.core.launch.JobOperator;
import org.springframework.batch.core.step.StepExecution;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class NextJobRunner {

	private final JobBuilder jobBuilder;
	private final JobOperator jobOperator;
	private final PreviousStepSuccessValidator previousStepSuccessValidator;

	@SneakyThrows
	@SuppressWarnings("ReturnCount")
	public void scheduleNext(StepExecution previousStepExecution) {
		String previousStepName = previousStepExecution.getStepName();
		if (!ExitStatus.COMPLETED.equals(previousStepExecution.getExitStatus())) {
			log.error("Not launching next step, because previous step {} was not successful.", previousStepName);
			return;
		}

		JobExecution previousJobExecution = previousStepExecution.getJobExecution();
		if (!ExitStatus.COMPLETED.equals(previousStepExecution.getJobExecution().getExitStatus())) {
			log.error("Not launching next step, because previous job {} was not successful.", previousJobExecution.getJobInstance().getJobName());
			return;
		}

		if (!previousStepSuccessValidator.wasSuccessful(previousStepExecution)) {
			log.error("Not launching next step, because previous step {} validation was not considered successful.", previousStepName);
			return;
		}

		final Job job = jobBuilder.buildNext();
		if (job == null) {
			return;
		}
		log.info("Launching new job with next step, because previous step {} was successful.", previousStepName);
		// the job's incrementer provides the parameters of the new job instance
		jobOperator.start(job, new JobParameters());
	}

}
