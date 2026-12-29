package com.cezarykluczynski.stapi.etl.common.service.step.check.snapshot

import com.cezarykluczynski.stapi.etl.common.service.step.check.StepCheckProperties
import com.cezarykluczynski.stapi.etl.common.service.step.check.StepCheckStore
import spock.lang.Specification
import tools.jackson.databind.json.JsonMapper

class ReleaseSnapshotProviderTest extends Specification {

	static final String URL = 'https://stapi.co'
	static final String NAME = 'release/2026-12/COMPANY.json.gz'

	ApiSnapshotReader apiSnapshotReaderMock
	ApiConnector apiConnectorMock
	StepCheckStore stepCheckStoreMock
	JsonMapper jsonMapper
	ReleaseSnapshotProvider releaseSnapshotProvider

	void setup() {
		apiSnapshotReaderMock = Mock()
		apiConnectorMock = Mock()
		stepCheckStoreMock = Mock()
		jsonMapper = JsonMapper.builder().build()
		releaseSnapshotProvider = new ReleaseSnapshotProvider(apiSnapshotReaderMock, apiConnectorMock, stepCheckStoreMock,
				new StepCheckProperties(releaseUrl: URL), jsonMapper)
	}

	void "provides data version"() {
		when:
		String version = releaseSnapshotProvider.provideVersion()

		then:
		1 * apiConnectorMock.get(URL + '/api/v1/rest/common/dataVersion') >> jsonMapper.readTree('{"dataVersion": "2026-12"}')
		0 * _
		version == '2026-12'
	}

	void "reads records from the API once, then from the store"() {
		given:
		ApiSnapshot apiSnapshot = new ApiSnapshot(EntityType.COMPANY, [CO2: jsonMapper.readTree('{"uid": "CO2", "name": "Zoë"}'),
				CO1: jsonMapper.readTree('{"uid": "CO1"}')])
		byte[] saved = null

		when:
		ApiSnapshot first = releaseSnapshotProvider.provide(EntityType.COMPANY, '2026-12')

		then:
		1 * stepCheckStoreMock.find(NAME) >> Optional.empty()
		1 * apiSnapshotReaderMock.read(URL, EntityType.COMPANY) >> apiSnapshot
		1 * stepCheckStoreMock.save(NAME, _ as byte[]) >> { String name, byte[] content -> saved = content }
		0 * _
		first == apiSnapshot

		when:
		ApiSnapshot second = releaseSnapshotProvider.provide(EntityType.COMPANY, '2026-12')

		then:
		1 * stepCheckStoreMock.find(NAME) >> Optional.of(saved)
		0 * _
		second == apiSnapshot
		second.records().keySet().toList() == ['CO2', 'CO1']
	}

	void "provides records when they cannot be saved"() {
		given:
		ApiSnapshot apiSnapshot = new ApiSnapshot(EntityType.COMPANY, [CO1: jsonMapper.readTree('{"uid": "CO1"}')])

		when:
		ApiSnapshot provided = releaseSnapshotProvider.provide(EntityType.COMPANY, '2026-12')

		then:
		1 * stepCheckStoreMock.find(NAME) >> Optional.empty()
		1 * apiSnapshotReaderMock.read(URL, EntityType.COMPANY) >> apiSnapshot
		1 * stepCheckStoreMock.save(NAME, _ as byte[]) >> { throw new IllegalStateException('Access denied') }
		0 * _
		provided == apiSnapshot
	}

}
