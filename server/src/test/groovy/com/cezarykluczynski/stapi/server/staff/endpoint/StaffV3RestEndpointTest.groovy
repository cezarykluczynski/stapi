package com.cezarykluczynski.stapi.server.staff.endpoint

import com.cezarykluczynski.stapi.client.rest.model.StaffV3FullResponse
import com.cezarykluczynski.stapi.server.common.endpoint.AbstractRestEndpointTest
import com.cezarykluczynski.stapi.server.staff.reader.StaffV3RestReader

class StaffV3RestEndpointTest extends AbstractRestEndpointTest {

	private static final String UID = 'UID'

	private StaffV3RestReader staffV3RestReaderMock

	private StaffV3RestEndpoint staffV3RestEndpoint

	void setup() {
		staffV3RestReaderMock = Mock()
		staffV3RestEndpoint = new StaffV3RestEndpoint(staffV3RestReaderMock)
	}

	void "passes get call to StaffV3RestReader"() {
		given:
		StaffV3FullResponse staffV3FullResponse = Mock()

		when:
		StaffV3FullResponse staffV3FullResponseOutput = staffV3RestEndpoint.getStaff(UID)

		then:
		1 * staffV3RestReaderMock.readFull(UID) >> staffV3FullResponse
		staffV3FullResponseOutput == staffV3FullResponse
	}

}
