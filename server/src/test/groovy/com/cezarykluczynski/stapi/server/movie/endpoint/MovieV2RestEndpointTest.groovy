package com.cezarykluczynski.stapi.server.movie.endpoint

import com.cezarykluczynski.stapi.client.rest.model.MovieV2FullResponse
import com.cezarykluczynski.stapi.server.common.endpoint.AbstractRestEndpointTest
import com.cezarykluczynski.stapi.server.movie.reader.MovieV2RestReader

class MovieV2RestEndpointTest extends AbstractRestEndpointTest {

	private static final String UID = 'UID'

	private MovieV2RestReader movieV2RestReaderMock

	private MovieV2RestEndpoint movieV2RestEndpoint

	void setup() {
		movieV2RestReaderMock = Mock()
		movieV2RestEndpoint = new MovieV2RestEndpoint(movieV2RestReaderMock)
	}

	void "passes get call to MovieV2RestReader"() {
		given:
		MovieV2FullResponse movieV2FullResponse = Mock()

		when:
		MovieV2FullResponse movieV2FullResponseOutput = movieV2RestEndpoint.getMovie(UID)

		then:
		1 * movieV2RestReaderMock.readFull(UID) >> movieV2FullResponse
		movieV2FullResponseOutput == movieV2FullResponse
	}

}
