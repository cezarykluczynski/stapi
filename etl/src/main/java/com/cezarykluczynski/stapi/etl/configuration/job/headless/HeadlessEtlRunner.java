package com.cezarykluczynski.stapi.etl.configuration.job.headless;

import com.cezarykluczynski.stapi.etl.common.backup.BackupAfterStepExecutor;
import com.cezarykluczynski.stapi.etl.common.backup.BackupAfterStepProperties;
import com.cezarykluczynski.stapi.etl.common.service.step.check.FailedStepRecorder;
import com.cezarykluczynski.stapi.etl.common.service.step.check.StepCheckExecutor;
import com.cezarykluczynski.stapi.etl.configuration.job.JobBuilder;
import com.cezarykluczynski.stapi.etl.configuration.job.StepCreationException;
import com.cezarykluczynski.stapi.etl.configuration.job.success.PreviousStepSuccessValidator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.Entity;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.job.parameters.JobParameters;
import org.springframework.batch.core.launch.JobOperator;
import org.springframework.batch.core.step.StepExecution;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.ExitCodeGenerator;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import java.util.Comparator;

/**
 * Runs the remaining ETL steps one after another in the calling thread, and stops at the first step that fails or
 * does not pass validation or its check, or after {@code etl.headless.max-steps} steps. The result is available as the exit code; the
 * server's main method exits with it.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@ConditionalOnProperty(value = "etl.headless.enabled", havingValue = "true")
@ConditionalOnProperty(value = "etl.step-fix.enabled", havingValue = "false", matchIfMissing = true)
public class HeadlessEtlRunner implements ApplicationRunner, ExitCodeGenerator {

	public static final int EXIT_CODE_COMPLETED = 0;
	public static final int EXIT_CODE_STEP_FAILED = 2;
	public static final int EXIT_CODE_VALIDATION_FAILED = 3;
	public static final int EXIT_CODE_STEPS_REMAINING = 4;
	public static final int EXIT_CODE_BACKUP_FAILED = 5;
	public static final int EXIT_CODE_CHECK_FAILED = 6;

	private final JobBuilder jobBuilder;
	private final JobOperator jobOperator;
	private final BackupAfterStepExecutor backupAfterStepExecutor;
	private final BackupAfterStepProperties backupAfterStepProperties;
	private final PreviousStepSuccessValidator previousStepSuccessValidator;
	private final StepCheckExecutor stepCheckExecutor;
	private final FailedStepRecorder failedStepRecorder;
	private final HeadlessEtlProperties headlessEtlProperties;

	private int exitCode = EXIT_CODE_STEP_FAILED;

	@Override
	public void run(ApplicationArguments args) throws Exception {
		try {
			exitCode = runRemainingSteps();
		} catch (StepCreationException e) {
			log.error("ETL stopped, because step {} could not be created.", e.getStepName(), e);
			failedStepRecorder.record(e.getStepName(), e);
			exitCode = EXIT_CODE_STEP_FAILED;
		}
	}

	@Override
	public int getExitCode() {
		return exitCode;
	}

	private int runRemainingSteps() throws Exception {
		Integer maxSteps = headlessEtlProperties.getMaxSteps();
		int stepsRun = 0;
		Job job = jobBuilder.buildNext();
		while (job != null) {
			if (maxSteps != null && stepsRun >= maxSteps) {
				log.info("ETL paused after {} step(s), as set by etl.headless.max-steps; steps remain.", stepsRun);
				return EXIT_CODE_STEPS_REMAINING;
			}
			// the job's incrementer gives every step its own job instance
			JobExecution jobExecution = jobOperator.start(job, new JobParameters());
			StepExecution stepExecution = jobExecution.getStepExecutions().stream()
					.max(Comparator.comparing(Entity::getId))
					.orElse(null);
			if (stepExecution == null || !BatchStatus.COMPLETED.equals(jobExecution.getStatus())) {
				log.error("ETL stopped, because job execution {} ended with status {}.", jobExecution.getId(), jobExecution.getStatus());
				if (stepExecution != null) {
					failedStepRecorder.record(stepExecution);
				}
				return EXIT_CODE_STEP_FAILED;
			}
			int stepExitCode = validateAndBackUp(stepExecution);
			if (stepExitCode != EXIT_CODE_COMPLETED) {
				return stepExitCode;
			}
			log.info("Step {} completed and validated.", stepExecution.getStepName());
			stepsRun++;
			job = jobBuilder.buildNext();
		}
		log.info("ETL completed, no steps left to run.");
		return EXIT_CODE_COMPLETED;
	}

	private int validateAndBackUp(StepExecution stepExecution) {
		String stepName = stepExecution.getStepName();
		// validated before the backup, so that a step that failed validation leaves no checkpoint, and a resumed run restores
		// the previous step and runs this one again
		if (!previousStepSuccessValidator.wasSuccessful(stepExecution)) {
			log.error("ETL stopped, because step {} was not considered successful by validation.", stepName);
			return EXIT_CODE_VALIDATION_FAILED;
		}
		if (!stepCheckExecutor.execute(stepExecution)) {
			log.error("ETL stopped, because the check of step {} found a problem.", stepName);
			return EXIT_CODE_CHECK_FAILED;
		}
		if (!backupAfterStepExecutor.execute(stepExecution) && backupAfterStepProperties.isFailOnError()) {
			log.error("ETL stopped, because the backup after step {} failed, and etl.backup-after-step.fail-on-error is set.", stepName);
			return EXIT_CODE_BACKUP_FAILED;
		}
		return EXIT_CODE_COMPLETED;
	}

}
