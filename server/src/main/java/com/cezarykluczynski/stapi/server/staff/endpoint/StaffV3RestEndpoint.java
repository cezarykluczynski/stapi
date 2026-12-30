package com.cezarykluczynski.stapi.server.staff.endpoint;

import com.cezarykluczynski.stapi.client.rest.model.StaffV3FullResponse;
import com.cezarykluczynski.stapi.server.configuration.CxfConfiguration;
import com.cezarykluczynski.stapi.server.staff.reader.StaffV3RestReader;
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
public class StaffV3RestEndpoint {

	public static final String ADDRESS = "/v3/rest/staff";

	private final StaffV3RestReader staffV3RestReader;

	public StaffV3RestEndpoint(StaffV3RestReader staffV3RestReader) {
		this.staffV3RestReader = staffV3RestReader;
	}

	@GET
	@Consumes(MediaType.APPLICATION_JSON)
	public StaffV3FullResponse getStaff(@QueryParam("uid") String uid) {
		return staffV3RestReader.readFull(uid);
	}

}
