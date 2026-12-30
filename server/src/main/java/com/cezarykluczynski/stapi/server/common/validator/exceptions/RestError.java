package com.cezarykluczynski.stapi.server.common.validator.exceptions;

public class RestError {

	private String code;

	private String message;

	public RestError(String code, String message) {
		this.code = code;
		this.message = message;
	}

	public String getCode() {
		return code;
	}

	public String getMessage() {
		return message;
	}

	// the only one returned before message was added, kept for API users that read it
	public String getDescription() {
		return message;
	}
}
