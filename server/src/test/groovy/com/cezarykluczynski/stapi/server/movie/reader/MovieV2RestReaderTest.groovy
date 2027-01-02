package com.cezarykluczynski.stapi.server.movie.reader

import com.cezarykluczynski.stapi.client.rest.model.MovieV2Full
import com.cezarykluczynski.stapi.client.rest.model.MovieV2FullResponse
import com.cezarykluczynski.stapi.model.movie.entity.Movie
import com.cezarykluczynski.stapi.server.common.validator.exceptions.MissingUIDException
import com.cezarykluczynski.stapi.server.common.validator.exceptions.UidNotFoundException
import com.cezarykluczynski.stapi.server.movie.dto.MovieRestBeanParams
import com.cezarykluczynski.stapi.server.movie.mapper.MovieFullRestMapper
import com.cezarykluczynski.stapi.server.movie.query.MovieRestQuery
import com.google.common.collect.Lists
import org.springframework.data.domain.Page
import spock.lang.Specification

class MovieV2RestReaderTest extends Specification {

	private static final String UID = 'UID'

	private MovieRestQuery movieRestQueryBuilderMock

	private MovieFullRestMapper movieFullRestMapperMock

	private MovieV2RestReader movieV2RestReader

	void setup() {
		movieRestQueryBuilderMock = Mock()
		movieFullRestMapperMock = Mock()
		movieV2RestReader = new MovieV2RestReader(movieRestQueryBuilderMock, movieFullRestMapperMock)
	}

	void "passed UID to queryBuilder, then to mapper, and returns result"() {
		given:
		MovieV2Full movieV2Full = Mock()
		Movie movie = Mock()
		List<Movie> movieList = Lists.newArrayList(movie)
		Page<Movie> moviePage = Mock()

		when:
		MovieV2FullResponse movieResponseOutput = movieV2RestReader.readFull(UID)

		then:
		1 * movieRestQueryBuilderMock.query(_ as MovieRestBeanParams) >> {
			MovieRestBeanParams movieRestBeanParams ->
				assert movieRestBeanParams.uid == UID
				moviePage
		}
		1 * moviePage.content >> movieList
		1 * movieFullRestMapperMock.mapV2Full(movie) >> movieV2Full
		0 * _
		movieResponseOutput.movie == movieV2Full
	}

	void "throws exception when there is no entity with the given UID"() {
		given:
		Page<Movie> moviePage = Mock()

		when:
		movieV2RestReader.readFull(UID)

		then:
		1 * movieRestQueryBuilderMock.query(_ as MovieRestBeanParams) >> moviePage
		1 * moviePage.content >> []
		0 * _
		thrown(UidNotFoundException)
	}

	void "requires UID in full request"() {
		when:
		movieV2RestReader.readFull(null)

		then:
		thrown(MissingUIDException)
	}

}
