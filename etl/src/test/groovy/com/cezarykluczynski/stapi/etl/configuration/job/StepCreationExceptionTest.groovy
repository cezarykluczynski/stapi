package com.cezarykluczynski.stapi.etl.configuration.job

import spock.lang.Specification

class StepCreationExceptionTest extends Specification {

	void "has name of the step and the cause"() {
		given:
		Throwable cause = new IllegalStateException('No pages')

		when:
		StepCreationException stepCreationException = new StepCreationException('CREATE_ANIMALS', cause)

		then:
		stepCreationException.stepName == 'CREATE_ANIMALS'
		stepCreationException.message == 'Step CREATE_ANIMALS could not be created'
		stepCreationException.cause == cause
	}

}
