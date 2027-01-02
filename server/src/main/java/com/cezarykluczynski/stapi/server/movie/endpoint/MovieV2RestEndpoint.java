package com.cezarykluczynski.stapi.server.movie.endpoint;

import com.cezarykluczynski.stapi.client.rest.model.MovieV2FullResponse;
import com.cezarykluczynski.stapi.server.configuration.CxfConfiguration;
import com.cezarykluczynski.stapi.server.movie.reader.MovieV2RestReader;
import com.cezarykluczynski.stapi.util.constant.ContentType;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import org.apache.cxf.rs.security.cors.CrossOriginResourceSharing;
import org.springframework.stereotype.Service;

@Service
@Produces(ContentType.APPLICATION_JSON_CHARSET_UTF8)
@CrossOriginResourceSharing(allowAllOrigins = CxfConfiguration.CORS_ALLOW_ALL_ORIGINS, maxAge = CxfConfiguration.CORS_MAX_AGE)
public class MovieV2RestEndpoint {

	public static final String ADDRESS = "/v2/rest/movie";

	private final MovieV2RestReader movieV2RestReader;

	public MovieV2RestEndpoint(MovieV2RestReader movieV2RestReader) {
		this.movieV2RestReader = movieV2RestReader;
	}

	@GET
	@Consumes(MediaType.APPLICATION_JSON)
	public MovieV2FullResponse getMovie(@QueryParam("uid") String uid) {
		return movieV2RestReader.readFull(uid);
	}

}
