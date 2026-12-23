package com.cezarykluczynski.stapi.etl.template.starship_class.processor

import com.cezarykluczynski.stapi.etl.common.dto.FixedValueHolder
import com.cezarykluczynski.stapi.etl.template.starship_class.dto.ActivityPeriodDTO
import spock.lang.Specification

class StarshipClassActivityPeriodFixedValueProviderTest extends Specification {

	private StarshipClassActivityPeriodFixedValueProvider starshipClassActivityPeriodFixedValueProvider

	void setup() {
		starshipClassActivityPeriodFixedValueProvider = new StarshipClassActivityPeriodFixedValueProvider()
	}

	void "provides activity period for known title"() {
		when:
		FixedValueHolder<ActivityPeriodDTO> fixedValueHolder = starshipClassActivityPeriodFixedValueProvider.getSearchedValue('Soyuz class')

		then:
		fixedValueHolder.found
		fixedValueHolder.value == ActivityPeriodDTO.of('2270s', '2280s')
	}

	void "does not provide activity period for unknown title"() {
		expect:
		!starshipClassActivityPeriodFixedValueProvider.getSearchedValue('Unknown').found
	}

}
