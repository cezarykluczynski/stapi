package com.cezarykluczynski.stapi.etl.common.service.step.check.tool

import com.cezarykluczynski.stapi.etl.common.service.step.check.StepCheckProperties
import com.cezarykluczynski.stapi.etl.common.service.step.check.snapshot.ApiSnapshotReader
import com.cezarykluczynski.stapi.etl.common.service.step.check.snapshot.EntityType
import spock.lang.Specification
import tools.jackson.databind.json.JsonMapper

class GetRecordToolTest extends Specification {

	JsonMapper jsonMapper = JsonMapper.builder().build()
	ApiSnapshotReader apiSnapshotReaderMock = Mock()
	GetRecordTool getRecordTool = new GetRecordTool(apiSnapshotReaderMock, new StepCheckProperties())

	void "reads a record from the right side"() {
		when:
		String answer = getRecordTool.run(jsonMapper.readTree('{"entity_type": "MAGAZINE", "uid": "M1", "side": "' + side + '"}'), null, null)

		then:
		1 * apiSnapshotReaderMock.readRecord(url, EntityType.MAGAZINE, 'M1') >> Optional.of(jsonMapper.readTree('{"uid": "M1"}'))
		0 * _
		answer == '{"uid":"M1"}'

		where:
		side      | url
		'release' | 'https://stapi.co'
		'current' | 'http://localhost:8686'
	}

	void "tells that there is no record"() {
		when:
		String answer = getRecordTool.run(jsonMapper.readTree('{"entity_type": "MAGAZINE", "uid": "M1", "side": "release"}'), null, null)

		then:
		1 * apiSnapshotReaderMock.readRecord(*_) >> Optional.empty()
		0 * _
		answer == 'not found'
	}

}
