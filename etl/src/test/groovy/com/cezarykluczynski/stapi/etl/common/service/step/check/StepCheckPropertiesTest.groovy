package com.cezarykluczynski.stapi.etl.common.service.step.check

import spock.lang.Specification

class StepCheckPropertiesTest extends Specification {

	void "does not print secrets"() {
		given:
		StepCheckProperties stepCheckProperties = new StepCheckProperties()
		stepCheckProperties.claude.apiKey = 'secret'
		stepCheckProperties.database.password = 'secret'

		expect:
		!stepCheckProperties.toString().contains('secret')
	}

}
