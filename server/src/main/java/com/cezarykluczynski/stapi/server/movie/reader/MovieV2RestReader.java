package com.cezarykluczynski.stapi.server.movie.reader;

import com.cezarykluczynski.stapi.client.rest.model.MovieV2FullResponse;
import com.cezarykluczynski.stapi.model.movie.entity.Movie;
import com.cezarykluczynski.stapi.server.common.reader.FullReader;
import com.cezarykluczynski.stapi.server.common.validator.StaticValidator;
import com.cezarykluczynski.stapi.server.movie.dto.MovieRestBeanParams;
import com.cezarykluczynski.stapi.server.movie.mapper.MovieFullRestMapper;
import com.cezarykluczynski.stapi.server.movie.query.MovieRestQuery;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;

@Service
public class MovieV2RestReader implements FullReader<MovieV2FullResponse> {

	private final MovieRestQuery movieRestQuery;

	private final MovieFullRestMapper movieFullRestMapper;

	public MovieV2RestReader(MovieRestQuery movieRestQuery,
			MovieFullRestMapper movieFullRestMapper) {
		this.movieRestQuery = movieRestQuery;
		this.movieFullRestMapper = movieFullRestMapper;
	}

	@Override
	public MovieV2FullResponse readFull(String uid) {
		StaticValidator.requireUid(uid);
		MovieRestBeanParams movieRestBeanParams = new MovieRestBeanParams();
		movieRestBeanParams.setUid(uid);
		Page<Movie> moviePage = movieRestQuery.query(movieRestBeanParams);
		MovieV2FullResponse movieResponse = new MovieV2FullResponse();
		movieResponse.setMovie(movieFullRestMapper
				.mapV2Full(StaticValidator.requireFound(moviePage.getContent())));
		return movieResponse;
	}

}
