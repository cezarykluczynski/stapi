package com.cezarykluczynski.stapi.etl.common.service.step.check

import spock.lang.Specification
import tools.jackson.databind.json.JsonMapper

class StepCheckCostsTest extends Specification {

	static final String FILE_NAME = 'check-costs.json'

	StepCheckStore stepCheckStoreMock
	StepCheckCosts stepCheckCosts

	void setup() {
		stepCheckStoreMock = Mock()
		stepCheckCosts = create()
	}

	void "adds to the costs of earlier processes of the run"() {
		given:
		byte[] saved = null

		when:
		double total = stepCheckCosts.total
		stepCheckCosts.add(1.5d)

		then:
		1 * stepCheckStoreMock.find(FILE_NAME) >> Optional.empty()
		1 * stepCheckStoreMock.save(FILE_NAME, _ as byte[]) >> { String name, byte[] content -> saved = content }
		0 * _
		total == 0
		stepCheckCosts.total == 1.5d

		when: 'the run is resumed'
		stepCheckCosts = create()
		stepCheckCosts.add(0.25d)

		then:
		1 * stepCheckStoreMock.find(FILE_NAME) >> Optional.of(saved)
		1 * stepCheckStoreMock.save(FILE_NAME, _ as byte[])
		0 * _
		stepCheckCosts.total == 1.75d
	}

	void "keeps the total when it cannot be saved"() {
		when:
		stepCheckCosts.add(1.5d)

		then:
		1 * stepCheckStoreMock.find(FILE_NAME) >> Optional.empty()
		1 * stepCheckStoreMock.save(FILE_NAME, _ as byte[]) >> { throw new IllegalStateException('No place') }
		0 * _
		stepCheckCosts.total == 1.5d
	}

	private StepCheckCosts create() {
		new StepCheckCosts(stepCheckStoreMock, JsonMapper.builder().build())
	}

}
