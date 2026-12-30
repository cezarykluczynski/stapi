package com.cezarykluczynski.stapi.server.performer.endpoint;

import com.cezarykluczynski.stapi.client.rest.model.PerformerV3FullResponse;
import com.cezarykluczynski.stapi.server.configuration.CxfConfiguration;
import com.cezarykluczynski.stapi.server.performer.reader.PerformerV3RestReader;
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
public class PerformerV3RestEndpoint {

	public static final String ADDRESS = "/v3/rest/performer";

	private final PerformerV3RestReader performerV3RestReader;

	public PerformerV3RestEndpoint(PerformerV3RestReader performerV3RestReader) {
		this.performerV3RestReader = performerV3RestReader;
	}

	@GET
	@Consumes(MediaType.APPLICATION_JSON)
	public PerformerV3FullResponse getPerformer(@QueryParam("uid") String uid) {
		return performerV3RestReader.readFull(uid);
	}

}
