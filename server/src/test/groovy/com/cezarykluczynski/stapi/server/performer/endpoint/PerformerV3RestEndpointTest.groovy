package com.cezarykluczynski.stapi.server.performer.endpoint

import com.cezarykluczynski.stapi.client.rest.model.PerformerV3FullResponse
import com.cezarykluczynski.stapi.server.common.endpoint.AbstractRestEndpointTest
import com.cezarykluczynski.stapi.server.performer.reader.PerformerV3RestReader

class PerformerV3RestEndpointTest extends AbstractRestEndpointTest {

	private static final String UID = 'UID'

	private PerformerV3RestReader performerV3RestReaderMock

	private PerformerV3RestEndpoint performerV3RestEndpoint

	void setup() {
		performerV3RestReaderMock = Mock()
		performerV3RestEndpoint = new PerformerV3RestEndpoint(performerV3RestReaderMock)
	}

	void "passes get call to PerformerV3RestReader"() {
		given:
		PerformerV3FullResponse performerV3FullResponse = Mock()

		when:
		PerformerV3FullResponse performerV3FullResponseOutput = performerV3RestEndpoint.getPerformer(UID)

		then:
		1 * performerV3RestReaderMock.readFull(UID) >> performerV3FullResponse
		performerV3FullResponseOutput == performerV3FullResponse
	}

}
