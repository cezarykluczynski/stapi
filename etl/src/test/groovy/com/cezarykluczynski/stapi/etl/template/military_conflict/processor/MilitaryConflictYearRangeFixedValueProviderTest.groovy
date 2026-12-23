package com.cezarykluczynski.stapi.etl.template.military_conflict.processor

import com.cezarykluczynski.stapi.etl.common.dto.FixedValueHolder
import com.cezarykluczynski.stapi.etl.template.common.dto.datetime.YearRange
import spock.lang.Specification

class MilitaryConflictYearRangeFixedValueProviderTest extends Specification {

	private MilitaryConflictYearRangeFixedValueProvider militaryConflictYearRangeFixedValueProvider

	void setup() {
		militaryConflictYearRangeFixedValueProvider = new MilitaryConflictYearRangeFixedValueProvider()
	}

	void "provides year range for known title"() {
		when:
		FixedValueHolder<YearRange> fixedValueHolder = militaryConflictYearRangeFixedValueProvider.getSearchedValue('World War III')

		then:
		fixedValueHolder.found
		fixedValueHolder.value == YearRange.of(2026, 2053)
	}

	void "does not provide year range for unknown title"() {
		expect:
		!militaryConflictYearRangeFixedValueProvider.getSearchedValue('Unknown').found
	}

}
