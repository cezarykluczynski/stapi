package com.cezarykluczynski.stapi.etl.common.service.step.check.log

import spock.lang.Specification

class LogPatternTest extends Specification {

	void "replaces variable parts"() {
		expect:
		LogPattern.of(message) == pattern

		where:
		message                                                    | pattern
		'WARN A: Page "Riker, William" has 12 sections'            | 'WARN A: Page # has # sections'
		"WARN A: Page 'Q' is not a list: [a, b]"                   | 'WARN A: Page # is not a list: #'
		"WARN A: It's not the captain's page <title=X>"            | "WARN A: It's not the captain's page #"
		'ERROR A: line one\n\tline  two'                           | 'ERROR A: line one line two'
	}

	void "shortens long messages"() {
		expect:
		LogPattern.of('x' * 1000).length() == 300
	}

}
