package com.cezarykluczynski.stapi.etl.configuration.job.service;

import com.google.common.collect.Lists;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.job.JobInstance;
import org.springframework.batch.core.job.parameters.JobParameters;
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

		JobInstance jobInstance = jobInstanceDao.getJobInstance(jobName, new JobParameters());

		if (jobInstance == null) {
			return stepExecutionList;
		}

		List<JobExecution> jobExecutionList = jobExecutionDao.findJobExecutions(jobInstance);

		jobExecutionList.forEach(jobExecution -> {
			jobExecution.setExecutionContext(executionContextDao.getExecutionContext(jobExecution));
			stepExecutionList.addAll(stepExecutionDao.getStepExecutions(jobExecution));
		});

		return stepExecutionList;
	}

}
