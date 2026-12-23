package com.cezarykluczynski.stapi.etl.template.video.processor

import com.cezarykluczynski.stapi.etl.common.dto.FixedValueHolder
import com.cezarykluczynski.stapi.etl.template.common.dto.datetime.YearRange
import spock.lang.Specification

class VideoReleaseYearsFixedValueProviderTest extends Specification {

	private VideoReleaseYearsFixedValueProvider videoReleaseYearsFixedValueProvider

	void setup() {
		videoReleaseYearsFixedValueProvider = new VideoReleaseYearsFixedValueProvider()
	}

	void "provides years for known title"() {
		when:
		FixedValueHolder<YearRange> fixedValueHolder = videoReleaseYearsFixedValueProvider.getSearchedValue('ENT Season 1 DVD')

		then:
		fixedValueHolder.found
		fixedValueHolder.value.yearFrom == 2151
		fixedValueHolder.value.yearTo == 2152
	}

	void "does not provide years for unknown title"() {
		expect:
		!videoReleaseYearsFixedValueProvider.getSearchedValue('Unknown').found
	}

}
