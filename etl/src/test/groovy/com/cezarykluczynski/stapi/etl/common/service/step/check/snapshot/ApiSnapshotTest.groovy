package com.cezarykluczynski.stapi.etl.common.service.step.check.snapshot

import spock.lang.Specification
import tools.jackson.databind.JsonNode
import tools.jackson.databind.node.JsonNodeFactory

class ApiSnapshotTest extends Specification {

	void "keeps its own unmodifiable copy of records, in the same order"() {
		given:
		Map<String, JsonNode> records = [b: JsonNodeFactory.instance.objectNode(), a: JsonNodeFactory.instance.objectNode()]

		when:
		ApiSnapshot apiSnapshot = new ApiSnapshot(EntityType.STAFF, records)
		records.clear()

		then:
		apiSnapshot.records().keySet().toList() == ['b', 'a']

		when:
		apiSnapshot.records().clear()

		then:
		thrown(UnsupportedOperationException)
	}

}
