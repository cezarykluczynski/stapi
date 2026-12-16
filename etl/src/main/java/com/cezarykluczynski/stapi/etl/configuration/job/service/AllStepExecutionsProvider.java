package com.cezarykluczynski.stapi.etl.configuration.job.service;

import com.google.common.collect.Lists;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.repository.dao.ExecutionContextDao;
import org.springframework.batch.core.repository.dao.JobExecutionDao;
import org.springframework.batch.core.repository.dao.JobInstanceDao;
import org.springframework.batch.core.repository.dao.StepExecutionDao;
import org.springframework.batch.core.step.StepExecution;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class AllStepExecutionsProvider {

	private final JobInstanceDao jobInstanceDao;

	private final JobExecutionDao jobExecutionDao;

	private final StepExecutionDao stepExecutionDao;

	private final ExecutionContextDao executionContextDao;

	@SuppressFBWarnings("EI_EXPOSE_REP2")
	public AllStepExecutionsProvider(JobInstanceDao jobInstanceDao, JobExecutionDao jobExecutionDao,
			StepExecutionDao stepExecutionDao, ExecutionContextDao executionContextDao) {
		this.jobInstanceDao = jobInstanceDao;
		this.jobExecutionDao = jobExecutionDao;
		this.stepExecutionDao = stepExecutionDao;
		this.executionContextDao = executionContextDao;
	}

	public List<StepExecution> provide(String jobName) {
		List<StepExecution> stepExecutionList = Lists.newArrayList();

		// every launch has its own job instance (see UniqueRunIdIncrementer); databases from before Spring Batch 6 have one
		// instance without parameters that holds every step
		List<JobExecution> jobExecutionList = jobInstanceDao.getJobInstances(jobName).stream()
				.flatMap(jobInstance -> jobExecutionDao.findJobExecutions(jobInstance).stream())
				.toList();

		jobExecutionList.forEach(jobExecution -> {
			jobExecution.setExecutionContext(executionContextDao.getExecutionContext(jobExecution));
			stepExecutionList.addAll(stepExecutionDao.getStepExecutions(jobExecution));
		});

		return stepExecutionList;
	}

}
