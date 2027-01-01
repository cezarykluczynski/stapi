package com.cezarykluczynski.stapi.server.common.validator.exceptions

import jakarta.ws.rs.core.Response
import spock.lang.Specification

class UidNotFoundExceptionMapperTest extends Specification {

	private UidNotFoundExceptionMapper uidNotFoundExceptionMapper

	void setup() {
		uidNotFoundExceptionMapper = new UidNotFoundExceptionMapper()
	}

	void "maps UidNotFoundException to Response"() {
		given:
		UidNotFoundException uidNotFoundException = new UidNotFoundException()

		when:
		Response response = uidNotFoundExceptionMapper.toResponse(uidNotFoundException)

		then:
		response.status == Response.Status.NOT_FOUND.statusCode
		((RestError) response.entity).code == 'NOT_FOUND'
		((RestError) response.entity).message == 'There is no entity with the given UID'
		((RestError) response.entity).description == 'There is no entity with the given UID'
	}

}
