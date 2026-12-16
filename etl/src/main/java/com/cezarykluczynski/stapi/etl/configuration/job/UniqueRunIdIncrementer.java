package com.cezarykluczynski.stapi.etl.configuration.job;

import org.springframework.batch.core.job.parameters.JobParameters;
import org.springframework.batch.core.job.parameters.JobParametersBuilder;
import org.springframework.batch.core.job.parameters.JobParametersIncrementer;

import java.util.UUID;

/**
 * Gives every launch of the ETL job its own job instance. Every step runs in its own job execution; Spring Batch 6 no
 * longer allows starting another execution of a completed job instance, which Spring Batch 5 did for instances without
 * identifying parameters. A random value is used instead of a counter, because earlier runs may have left any value.
 */
public class UniqueRunIdIncrementer implements JobParametersIncrementer {

	static final String RUN_ID = "run.id";

	@Override
	public JobParameters getNext(JobParameters parameters) {
		return new JobParametersBuilder()
				.addString(RUN_ID, UUID.randomUUID().toString())
				.toJobParameters();
	}

}
