package com.cezarykluczynski.stapi.client.rest.facade;

import com.cezarykluczynski.stapi.client.rest.util.StapiRestSortSerializer;
import com.cezarykluczynski.stapi.client.rest.api.MovieApi;
import com.cezarykluczynski.stapi.client.rest.invoker.ApiException;
import com.cezarykluczynski.stapi.client.rest.model.MovieBaseResponse;
import com.cezarykluczynski.stapi.client.rest.model.MovieFullResponse;
import com.cezarykluczynski.stapi.client.rest.model.MovieSearchCriteria;
import com.cezarykluczynski.stapi.client.rest.model.MovieV2FullResponse;

public class Movie {

	private final MovieApi movieApi;

	public Movie(MovieApi movieApi) {
		this.movieApi = movieApi;
	}

	/**
	 * @deprecated use {@link #getV2(String)}, which also has external links
	 */
	@Deprecated
	public MovieFullResponse get(String uid) throws ApiException {
		return movieApi.v1GetMovie(uid);
	}

	public MovieV2FullResponse getV2(String uid) throws ApiException {
		return movieApi.v2GetMovie(uid);
	}

	public MovieBaseResponse search(MovieSearchCriteria movieSearchCriteria) throws ApiException {
		return movieApi.v1SearchMovies(movieSearchCriteria.getPageNumber(), movieSearchCriteria.getPageSize(),
				StapiRestSortSerializer.serialize(movieSearchCriteria.getSort()), movieSearchCriteria.getTitle(),
				movieSearchCriteria.getStardateFrom(), movieSearchCriteria.getStardateTo(), movieSearchCriteria.getYearFrom(),
				movieSearchCriteria.getYearTo(), movieSearchCriteria.getUsReleaseDateFrom(), movieSearchCriteria.getUsReleaseDateTo());
	}

}
