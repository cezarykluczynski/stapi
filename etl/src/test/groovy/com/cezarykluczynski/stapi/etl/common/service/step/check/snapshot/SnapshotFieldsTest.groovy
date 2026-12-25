package com.cezarykluczynski.stapi.etl.common.service.step.check.snapshot

import spock.lang.Specification
import spock.lang.Unroll
import tools.jackson.databind.json.JsonMapper

class SnapshotFieldsTest extends Specification {

	@Unroll('name of #json is #name')
	void "finds name of a record"() {
		expect:
		SnapshotFields.nameOf(JsonMapper.builder().build().readTree(json)) == name

		where:
		json                                 | name
		'{"uid": "A", "name": "Kirk"}'       | 'Kirk'
		'{"uid": "A", "title": "The Cage"}'  | 'The Cage'
		'{"uid": "A", "name": null}'         | 'A'
		'{}'                                 | '?'
	}

}
