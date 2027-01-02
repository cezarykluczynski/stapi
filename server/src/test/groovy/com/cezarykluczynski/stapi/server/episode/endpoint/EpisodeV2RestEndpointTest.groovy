package com.cezarykluczynski.stapi.server.episode.endpoint

import com.cezarykluczynski.stapi.client.rest.model.EpisodeV2FullResponse
import com.cezarykluczynski.stapi.server.common.endpoint.AbstractRestEndpointTest
import com.cezarykluczynski.stapi.server.episode.reader.EpisodeV2RestReader

class EpisodeV2RestEndpointTest extends AbstractRestEndpointTest {

	private static final String UID = 'UID'

	private EpisodeV2RestReader episodeV2RestReaderMock

	private EpisodeV2RestEndpoint episodeV2RestEndpoint

	void setup() {
		episodeV2RestReaderMock = Mock()
		episodeV2RestEndpoint = new EpisodeV2RestEndpoint(episodeV2RestReaderMock)
	}

	void "passes get call to EpisodeV2RestReader"() {
		given:
		EpisodeV2FullResponse episodeV2FullResponse = Mock()

		when:
		EpisodeV2FullResponse episodeV2FullResponseOutput = episodeV2RestEndpoint.getEpisode(UID)

		then:
		1 * episodeV2RestReaderMock.readFull(UID) >> episodeV2FullResponse
		episodeV2FullResponseOutput == episodeV2FullResponse
	}

}
