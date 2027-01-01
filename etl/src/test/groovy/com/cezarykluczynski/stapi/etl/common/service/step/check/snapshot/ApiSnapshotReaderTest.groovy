package com.cezarykluczynski.stapi.etl.common.service.step.check.snapshot

import com.cezarykluczynski.stapi.etl.common.service.step.check.StepCheckProperties
import spock.lang.Specification
import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper

class ApiSnapshotReaderTest extends Specification {

	static final String SEARCH_URL = 'https://stapi.co/api/v2/rest/spacecraftClass/search?pageNumber='
	static final String FULL_URL = 'https://stapi.co/api/v3/rest/spacecraftClass?uid='

	ApiConnector apiConnectorMock
	ApiSnapshotReader apiSnapshotReader

	void setup() {
		apiConnectorMock = Mock()
		apiSnapshotReader = new ApiSnapshotReader(apiConnectorMock, new StepCheckProperties(parallelRequests: 2))
	}

	void "reads full records from all pages"() {
		when:
		ApiSnapshot apiSnapshot = apiSnapshotReader.read('https://stapi.co/', EntityType.SPACECRAFT_CLASS)

		then:
		1 * apiConnectorMock.get(SEARCH_URL + '0&pageSize=100') >> searchResponse(3, false, 'A', 'B')
		1 * apiConnectorMock.get(SEARCH_URL + '1&pageSize=100') >> searchResponse(3, true, 'C')
		3 * apiConnectorMock.get(_ as String) >> { String url -> fullResponse(url - FULL_URL) }
		0 * _
		apiSnapshot.entityType() == EntityType.SPACECRAFT_CLASS
		apiSnapshot.records().keySet().toList() == ['A', 'B', 'C']
		apiSnapshot.records()['B'].path('name').asString() == 'Name B'
	}

	void "reads one full record"() {
		when:
		Optional<JsonNode> record = apiSnapshotReader.readRecord('https://stapi.co', EntityType.SPACECRAFT_CLASS, uid)

		then:
		1 * apiConnectorMock.get(FULL_URL + encodedUid) >> response
		0 * _
		record.present == present

		where:
		uid   | encodedUid | response                                                             | present
		'A'   | 'A'        | JsonMapper.builder().build().readTree('{"spacecraftClass": {"uid": "A"}}') | true
		'A&b' | 'A%26b'    | JsonMapper.builder().build().readTree('{"spacecraftClass": null}')   | false
	}

	void "record is empty when the API answers that it does not exist"() {
		when:
		Optional<JsonNode> record = apiSnapshotReader.readRecord('https://stapi.co', EntityType.SPACECRAFT_CLASS, 'A')

		then:
		1 * apiConnectorMock.get(FULL_URL + 'A') >> { throw new ApiRecordNotFoundException('status 404') }
		0 * _
		record.empty
	}

	void "reads an empty list"() {
		when:
		ApiSnapshot apiSnapshot = apiSnapshotReader.read('https://stapi.co', EntityType.SPACECRAFT_CLASS)

		then:
		1 * apiConnectorMock.get(SEARCH_URL + '0&pageSize=100') >> searchResponse(0, true)
		0 * _
		apiSnapshot.records() == [:]
	}

	void "reads records with the same uid once"() {
		when:
		ApiSnapshot apiSnapshot = apiSnapshotReader.read('https://stapi.co', EntityType.SPACECRAFT_CLASS)

		then:
		1 * apiConnectorMock.get(SEARCH_URL + '0&pageSize=100') >> searchResponse(3, true, 'A', 'B', 'A')
		1 * apiConnectorMock.get(FULL_URL + 'A') >> fullResponse('A')
		1 * apiConnectorMock.get(FULL_URL + 'B') >> fullResponse('B')
		0 * _
		apiSnapshot.records().keySet().toList() == ['A', 'B']
	}

	void "does not accept search pages with missing records"() {
		when:
		apiSnapshotReader.read('https://stapi.co', EntityType.SPACECRAFT_CLASS)

		then:
		1 * apiConnectorMock.get(SEARCH_URL + '0&pageSize=100') >> searchResponse(2, true, 'A')
		0 * _
		ApiSnapshotException apiSnapshotException = thrown(ApiSnapshotException)
		apiSnapshotException.message.contains('1 records instead of 2')
	}

	void "does not accept a response without a page"() {
		when:
		apiSnapshotReader.read('https://stapi.co', EntityType.SPACECRAFT_CLASS)

		then:
		1 * apiConnectorMock.get(_) >> json('{}')
		0 * _
		thrown(ApiSnapshotException)
	}

	void "does not accept a snapshot without some of the full records"() {
		given:
		ApiSnapshotException cause = new ApiSnapshotException('status 404')

		when:
		apiSnapshotReader.read('https://stapi.co', EntityType.SPACECRAFT_CLASS)

		then:
		1 * apiConnectorMock.get(SEARCH_URL + '0&pageSize=100') >> searchResponse(1, true, 'A')
		1 * apiConnectorMock.get(FULL_URL + 'A') >> { throw cause }
		0 * _
		ApiSnapshotException apiSnapshotException = thrown(ApiSnapshotException)
		apiSnapshotException.cause == cause

		when:
		apiSnapshotReader.read('https://stapi.co', EntityType.SPACECRAFT_CLASS)

		then:
		1 * apiConnectorMock.get(SEARCH_URL + '0&pageSize=100') >> searchResponse(1, true, 'A')
		1 * apiConnectorMock.get(FULL_URL + 'A') >> json('{"spacecraftClass": null}')
		0 * _
		thrown(ApiSnapshotException)
	}

	private static JsonNode searchResponse(int totalElements, boolean lastPage, String... uids) {
		String elements = uids.collect { "{\"uid\": \"$it\"}" }.join(',')
		json("""{"page": {"totalElements": $totalElements, "lastPage": $lastPage}, "sort": {"clauses": []}, "spacecraftClasses": [$elements]}""")
	}

	private static JsonNode fullResponse(String uid) {
		json("""{"spacecraftClass": {"uid": "$uid", "name": "Name $uid"}}""")
	}

	private static JsonNode json(String content) {
		JsonMapper.builder().build().readTree(content)
	}

}
