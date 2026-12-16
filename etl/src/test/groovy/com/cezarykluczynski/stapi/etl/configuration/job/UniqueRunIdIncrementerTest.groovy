package com.cezarykluczynski.stapi.etl.configuration.job

import org.springframework.batch.core.job.parameters.JobParameters
import org.springframework.batch.core.job.parameters.JobParametersBuilder
import spock.lang.Specification

class UniqueRunIdIncrementerTest extends Specification {

	UniqueRunIdIncrementer uniqueRunIdIncrementer = new UniqueRunIdIncrementer()

	void "gives a new, identifying run id each time, whatever the previous parameters were"() {
		given:
		JobParameters previous = new JobParametersBuilder().addString(UniqueRunIdIncrementer.RUN_ID, 'not-a-number').toJobParameters()

		when:
		JobParameters first = uniqueRunIdIncrementer.getNext(previous)
		JobParameters second = uniqueRunIdIncrementer.getNext(new JobParameters())

		then:
		first.getString(UniqueRunIdIncrementer.RUN_ID) != 'not-a-number'
		first.getString(UniqueRunIdIncrementer.RUN_ID) != second.getString(UniqueRunIdIncrementer.RUN_ID)
		first.getParameter(UniqueRunIdIncrementer.RUN_ID).identifying()
		first.parameters.size() == 1
	}

}
