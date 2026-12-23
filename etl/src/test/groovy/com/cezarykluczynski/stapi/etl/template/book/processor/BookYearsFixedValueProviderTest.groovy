package com.cezarykluczynski.stapi.etl.template.book.processor

import spock.lang.Specification

class BookYearsFixedValueProviderTest extends Specification {

	private static final String EXISTING_TITLE = 'Patterns of Interference'
	private static final String NONEXISTING_TITLE = 'NONEXISTING_TITLE'

	private BookYearsFixedValueProvider bookYearsFixedValueProvider

	void setup() {
		bookYearsFixedValueProvider = new BookYearsFixedValueProvider()
	}

	void "provides years"() {
		expect:
		bookYearsFixedValueProvider.getSearchedValue(EXISTING_TITLE).found
		bookYearsFixedValueProvider.getSearchedValue(EXISTING_TITLE).value.yearFrom == 2165
		bookYearsFixedValueProvider.getSearchedValue(EXISTING_TITLE).value.yearTo == 2166
	}

	void "provides missing years"() {
		expect:
		!bookYearsFixedValueProvider.getSearchedValue(NONEXISTING_TITLE).found
		bookYearsFixedValueProvider.getSearchedValue(NONEXISTING_TITLE).value == null
	}

}
