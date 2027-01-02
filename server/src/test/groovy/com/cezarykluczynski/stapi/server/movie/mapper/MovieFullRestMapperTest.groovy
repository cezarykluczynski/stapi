package com.cezarykluczynski.stapi.server.movie.mapper

import com.cezarykluczynski.stapi.client.rest.model.MovieFull
import com.cezarykluczynski.stapi.client.rest.model.MovieV2Full
import com.cezarykluczynski.stapi.model.external_link.entity.ExternalLink
import com.cezarykluczynski.stapi.model.external_link.entity.enums.ExternalLinkType
import com.cezarykluczynski.stapi.model.movie.entity.Movie
import org.mapstruct.factory.Mappers

class MovieFullRestMapperTest extends AbstractMovieMapperTest {

	private static final String LINK = 'LINK'

	private MovieFullRestMapper movieFullRestMapper

	void setup() {
		movieFullRestMapper = Mappers.getMapper(MovieFullRestMapper)
	}

	void "maps DB entity to full REST entity"() {
		given:
		Movie movie = createMovie()

		when:
		MovieFull movieFull = movieFullRestMapper.mapFull(movie)

		then:
		movieFull.uid == UID
		movieFull.mainDirector != null
		movieFull.title == TITLE
		movieFull.titleBulgarian == TITLE_BULGARIAN
		movieFull.titleCatalan == TITLE_CATALAN
		movieFull.titleChineseTraditional == TITLE_CHINESE_TRADITIONAL
		movieFull.titleGerman == TITLE_GERMAN
		movieFull.titleItalian == TITLE_ITALIAN
		movieFull.titleJapanese == TITLE_JAPANESE
		movieFull.titlePolish == TITLE_POLISH
		movieFull.titleRussian == TITLE_RUSSIAN
		movieFull.titleSerbian == TITLE_SERBIAN
		movieFull.titleSpanish == TITLE_SPANISH
		movieFull.stardateFrom == STARDATE_FROM
		movieFull.stardateTo == STARDATE_TO
		movieFull.yearFrom == YEAR_FROM
		movieFull.yearTo == YEAR_TO
		movieFull.usReleaseDate == US_RELEASE_DATE
		movieFull.writers.size() == movie.writers.size()
		movieFull.screenplayAuthors.size() == movie.screenplayAuthors.size()
		movieFull.storyAuthors.size() == movie.storyAuthors.size()
		movieFull.directors.size() == movie.directors.size()
		movieFull.producers.size() == movie.producers.size()
		movieFull.staff.size() == movie.staff.size()
		movieFull.performers.size() == movie.performers.size()
		movieFull.stuntPerformers.size() == movie.stuntPerformers.size()
		movieFull.standInPerformers.size() == movie.standInPerformers.size()
		movieFull.characters.size() == movie.characters.size()
	}

	void "maps DB entity to full REST V2 entity"() {
		given:
		Movie movie = createMovie()
		movie.externalLinks = [new ExternalLink(type: ExternalLinkType.IMDB, link: LINK)] as Set

		when:
		MovieV2Full movieV2Full = movieFullRestMapper.mapV2Full(movie)

		then:
		movieV2Full.uid == UID
		movieV2Full.mainDirector != null
		movieV2Full.title == TITLE
		movieV2Full.titleBulgarian == TITLE_BULGARIAN
		movieV2Full.titleCatalan == TITLE_CATALAN
		movieV2Full.titleChineseTraditional == TITLE_CHINESE_TRADITIONAL
		movieV2Full.titleGerman == TITLE_GERMAN
		movieV2Full.titleItalian == TITLE_ITALIAN
		movieV2Full.titleJapanese == TITLE_JAPANESE
		movieV2Full.titlePolish == TITLE_POLISH
		movieV2Full.titleRussian == TITLE_RUSSIAN
		movieV2Full.titleSerbian == TITLE_SERBIAN
		movieV2Full.titleSpanish == TITLE_SPANISH
		movieV2Full.stardateFrom == STARDATE_FROM
		movieV2Full.stardateTo == STARDATE_TO
		movieV2Full.yearFrom == YEAR_FROM
		movieV2Full.yearTo == YEAR_TO
		movieV2Full.usReleaseDate == US_RELEASE_DATE
		movieV2Full.writers.size() == movie.writers.size()
		movieV2Full.screenplayAuthors.size() == movie.screenplayAuthors.size()
		movieV2Full.storyAuthors.size() == movie.storyAuthors.size()
		movieV2Full.directors.size() == movie.directors.size()
		movieV2Full.producers.size() == movie.producers.size()
		movieV2Full.staff.size() == movie.staff.size()
		movieV2Full.performers.size() == movie.performers.size()
		movieV2Full.stuntPerformers.size() == movie.stuntPerformers.size()
		movieV2Full.standInPerformers.size() == movie.standInPerformers.size()
		movieV2Full.characters.size() == movie.characters.size()
		movieV2Full.externalLinks*.link == [LINK]
	}

}
