package com.cezarykluczynski.stapi.server.common.validator.exceptions;

public class UidNotFoundException extends RuntimeException {

	public UidNotFoundException() {
		super("There is no entity with the given UID");
	}

}
