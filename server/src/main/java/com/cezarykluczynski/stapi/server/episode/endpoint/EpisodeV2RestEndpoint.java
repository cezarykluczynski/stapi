package com.cezarykluczynski.stapi.server.episode.endpoint;

import com.cezarykluczynski.stapi.client.rest.model.EpisodeV2FullResponse;
import com.cezarykluczynski.stapi.server.configuration.CxfConfiguration;
import com.cezarykluczynski.stapi.server.episode.reader.EpisodeV2RestReader;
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
public class EpisodeV2RestEndpoint {

	public static final String ADDRESS = "/v2/rest/episode";

	private final EpisodeV2RestReader episodeV2RestReader;

	public EpisodeV2RestEndpoint(EpisodeV2RestReader episodeV2RestReader) {
		this.episodeV2RestReader = episodeV2RestReader;
	}

	@GET
	@Consumes(MediaType.APPLICATION_JSON)
	public EpisodeV2FullResponse getEpisode(@QueryParam("uid") String uid) {
		return episodeV2RestReader.readFull(uid);
	}

}
