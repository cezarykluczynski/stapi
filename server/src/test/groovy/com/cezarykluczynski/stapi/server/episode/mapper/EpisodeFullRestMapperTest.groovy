package com.cezarykluczynski.stapi.server.episode.mapper

import com.cezarykluczynski.stapi.client.rest.model.EpisodeFull
import com.cezarykluczynski.stapi.client.rest.model.EpisodeV2Full
import com.cezarykluczynski.stapi.model.episode.entity.Episode
import com.cezarykluczynski.stapi.model.external_link.entity.ExternalLink
import com.cezarykluczynski.stapi.model.external_link.entity.enums.ExternalLinkType
import org.mapstruct.factory.Mappers

class EpisodeFullRestMapperTest extends AbstractEpisodeMapperTest {

	private static final String LINK = 'LINK'

	private EpisodeFullRestMapper episodeFullRestMapper

	void setup() {
		episodeFullRestMapper = Mappers.getMapper(EpisodeFullRestMapper)
	}

	void "maps DB entity to full REST entity"() {
		given:
		Episode episode = createEpisode()

		when:
		EpisodeFull episodeFull = episodeFullRestMapper.mapFull(episode)

		then:
		episodeFull.uid == UID
		episodeFull.series != null
		episodeFull.season != null
		episodeFull.title == TITLE
		episodeFull.titleGerman == TITLE_GERMAN
		episodeFull.titleItalian == TITLE_ITALIAN
		episodeFull.titleJapanese == TITLE_JAPANESE
		episodeFull.seasonNumber == SEASON_NUMBER
		episodeFull.episodeNumber == EPISODE_NUMBER
		episodeFull.productionSerialNumber == PRODUCTION_SERIAL_NUMBER
		episodeFull.featureLength == FEATURE_LENGTH
		episodeFull.stardateFrom == STARDATE_FROM
		episodeFull.stardateTo == STARDATE_TO
		episodeFull.yearFrom == YEAR_FROM
		episodeFull.yearTo == YEAR_TO
		episodeFull.usAirDate == US_AIR_DATE
		episodeFull.finalScriptDate == FINAL_SCRIPT_DATE
		episodeFull.writers.size() == episode.writers.size()
		episodeFull.teleplayAuthors.size() == episode.teleplayAuthors.size()
		episodeFull.storyAuthors.size() == episode.storyAuthors.size()
		episodeFull.directors.size() == episode.directors.size()
		episodeFull.performers.size() == episode.performers.size()
		episodeFull.stuntPerformers.size() == episode.stuntPerformers.size()
		episodeFull.standInPerformers.size() == episode.standInPerformers.size()
		episodeFull.characters.size() == episode.characters.size()
	}

	void "maps DB entity to full REST V2 entity"() {
		given:
		Episode episode = createEpisode()
		episode.externalLinks = [new ExternalLink(type: ExternalLinkType.IMDB, link: LINK)] as Set

		when:
		EpisodeV2Full episodeV2Full = episodeFullRestMapper.mapV2Full(episode)

		then:
		episodeV2Full.uid == UID
		episodeV2Full.series != null
		episodeV2Full.season != null
		episodeV2Full.title == TITLE
		episodeV2Full.titleGerman == TITLE_GERMAN
		episodeV2Full.titleItalian == TITLE_ITALIAN
		episodeV2Full.titleJapanese == TITLE_JAPANESE
		episodeV2Full.seasonNumber == SEASON_NUMBER
		episodeV2Full.episodeNumber == EPISODE_NUMBER
		episodeV2Full.productionSerialNumber == PRODUCTION_SERIAL_NUMBER
		episodeV2Full.featureLength == FEATURE_LENGTH
		episodeV2Full.stardateFrom == STARDATE_FROM
		episodeV2Full.stardateTo == STARDATE_TO
		episodeV2Full.yearFrom == YEAR_FROM
		episodeV2Full.yearTo == YEAR_TO
		episodeV2Full.usAirDate == US_AIR_DATE
		episodeV2Full.finalScriptDate == FINAL_SCRIPT_DATE
		episodeV2Full.writers.size() == episode.writers.size()
		episodeV2Full.teleplayAuthors.size() == episode.teleplayAuthors.size()
		episodeV2Full.storyAuthors.size() == episode.storyAuthors.size()
		episodeV2Full.directors.size() == episode.directors.size()
		episodeV2Full.performers.size() == episode.performers.size()
		episodeV2Full.stuntPerformers.size() == episode.stuntPerformers.size()
		episodeV2Full.standInPerformers.size() == episode.standInPerformers.size()
		episodeV2Full.characters.size() == episode.characters.size()
		episodeV2Full.externalLinks*.link == [LINK]
	}

}
