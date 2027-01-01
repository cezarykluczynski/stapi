package com.cezarykluczynski.stapi.server.common.validator.exceptions;

import com.cezarykluczynski.stapi.util.constant.ContentType;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;

@Provider
@Produces(ContentType.APPLICATION_JSON_CHARSET_UTF8)
public class UidNotFoundExceptionMapper implements ExceptionMapper<UidNotFoundException> {

	@Override
	public Response toResponse(UidNotFoundException exception) {
		return Response
				.status(Response.Status.NOT_FOUND)
				.type(MediaType.APPLICATION_JSON)
				.entity(new RestError("NOT_FOUND", exception.getMessage()))
				.build();
	}

}
