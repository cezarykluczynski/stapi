package com.cezarykluczynski.stapi.etl.common.service.step.fix

import com.cezarykluczynski.stapi.etl.common.service.step.check.StepCheckStore
import spock.lang.Specification
import tools.jackson.databind.json.JsonMapper

class StepFixCostsTest extends Specification {

	void "keeps costs of corrections apart from those of checks"() {
		given:
		StepCheckStore stepCheckStoreMock = Mock()
		StepFixCosts stepFixCosts = new StepFixCosts(stepCheckStoreMock, JsonMapper.builder().build())

		when:
		stepFixCosts.add(2.5d)

		then:
		1 * stepCheckStoreMock.find('fixes/costs.json') >> Optional.of('{"total": 1.5}'.bytes)
		1 * stepCheckStoreMock.save('fixes/costs.json', '{"total":4.0}'.bytes)
		0 * _
		stepFixCosts.total == 4d
	}

}
