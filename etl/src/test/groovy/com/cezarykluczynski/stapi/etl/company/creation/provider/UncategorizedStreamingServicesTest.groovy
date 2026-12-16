package com.cezarykluczynski.stapi.etl.company.creation.provider

import spock.lang.Specification

class UncategorizedStreamingServicesTest extends Specification {

	void "lists page titles once each, in alphabetical order"() {
		expect:
		UncategorizedStreamingServices.TITLES == UncategorizedStreamingServices.TITLES.toUnique().toSorted()
		UncategorizedStreamingServices.TITLES.contains('YouTube')
	}

	void "tells whether a title is an uncategorized streaming service"() {
		expect:
		UncategorizedStreamingServices.contains('YouTube')
		!UncategorizedStreamingServices.contains('Netflix')
		!UncategorizedStreamingServices.contains(null)
	}

}
