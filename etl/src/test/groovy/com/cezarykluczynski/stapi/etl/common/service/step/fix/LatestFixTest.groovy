package com.cezarykluczynski.stapi.etl.common.service.step.fix

import spock.lang.Specification

class LatestFixTest extends Specification {

	void "shortens long texts"() {
		expect:
		LatestFix latestFix = new LatestFix('step_28_CREATE_MAGAZINES/1', false, title, reason)
		latestFix.title() == expectedTitle
		latestFix.reason()?.length() == expectedReasonLength

		where:
		title   | reason     | expectedTitle | expectedReasonLength
		'Title' | null       | 'Title'       | null
		null    | 'a' * 5000 | null          | 2000
	}

}
