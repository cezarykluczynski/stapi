package com.cezarykluczynski.stapi.etl.common.service.step.check.snapshot;

public class ApiSnapshotException extends RuntimeException {

	public ApiSnapshotException(String message) {
		super(message);
	}

	public ApiSnapshotException(String message, Throwable cause) {
		super(message, cause);
	}

}
