package com.cezarykluczynski.stapi.server.episode.reader

import com.cezarykluczynski.stapi.client.rest.model.EpisodeV2Full
import com.cezarykluczynski.stapi.client.rest.model.EpisodeV2FullResponse
import com.cezarykluczynski.stapi.model.episode.entity.Episode
import com.cezarykluczynski.stapi.server.common.validator.exceptions.MissingUIDException
import com.cezarykluczynski.stapi.server.common.validator.exceptions.UidNotFoundException
import com.cezarykluczynski.stapi.server.episode.dto.EpisodeRestBeanParams
import com.cezarykluczynski.stapi.server.episode.mapper.EpisodeFullRestMapper
import com.cezarykluczynski.stapi.server.episode.query.EpisodeRestQuery
import com.google.common.collect.Lists
import org.springframework.data.domain.Page
import spock.lang.Specification

class EpisodeV2RestReaderTest extends Specification {

	private static final String UID = 'UID'

	private EpisodeRestQuery episodeRestQueryBuilderMock

	private EpisodeFullRestMapper episodeFullRestMapperMock

	private EpisodeV2RestReader episodeV2RestReader

	void setup() {
		episodeRestQueryBuilderMock = Mock()
		episodeFullRestMapperMock = Mock()
		episodeV2RestReader = new EpisodeV2RestReader(episodeRestQueryBuilderMock, episodeFullRestMapperMock)
	}

	void "passed UID to queryBuilder, then to mapper, and returns result"() {
		given:
		EpisodeV2Full episodeV2Full = Mock()
		Episode episode = Mock()
		List<Episode> episodeList = Lists.newArrayList(episode)
		Page<Episode> episodePage = Mock()

		when:
		EpisodeV2FullResponse episodeResponseOutput = episodeV2RestReader.readFull(UID)

		then:
		1 * episodeRestQueryBuilderMock.query(_ as EpisodeRestBeanParams) >> {
			EpisodeRestBeanParams episodeRestBeanParams ->
				assert episodeRestBeanParams.uid == UID
				episodePage
		}
		1 * episodePage.content >> episodeList
		1 * episodeFullRestMapperMock.mapV2Full(episode) >> episodeV2Full
		0 * _
		episodeResponseOutput.episode == episodeV2Full
	}

	void "throws exception when there is no entity with the given UID"() {
		given:
		Page<Episode> episodePage = Mock()

		when:
		episodeV2RestReader.readFull(UID)

		then:
		1 * episodeRestQueryBuilderMock.query(_ as EpisodeRestBeanParams) >> episodePage
		1 * episodePage.content >> []
		0 * _
		thrown(UidNotFoundException)
	}

	void "requires UID in full request"() {
		when:
		episodeV2RestReader.readFull(null)

		then:
		thrown(MissingUIDException)
	}

}
