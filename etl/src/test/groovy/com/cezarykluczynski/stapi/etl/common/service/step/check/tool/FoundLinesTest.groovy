package com.cezarykluczynski.stapi.etl.common.service.step.check.tool

import spock.lang.Specification

class FoundLinesTest extends Specification {

	void "shows the first 100 lines"() {
		when:
		List<String> lines = FoundLines.toText((1..150)*.toString()).readLines()

		then:
		lines.size() == 101
		lines[0] == '150 lines found, the first 100:'
	}

}
