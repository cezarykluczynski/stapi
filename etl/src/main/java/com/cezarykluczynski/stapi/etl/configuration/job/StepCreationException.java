package com.cezarykluczynski.stapi.etl.configuration.job;

import lombok.Getter;

/**
 * A step, or its reader, could not be created, for example because a wiki category it reads is empty or has a new name.
 */
@Getter
public class StepCreationException extends RuntimeException {

	private final String stepName;

	public StepCreationException(String stepName, Throwable cause) {
		super(String.format("Step %s could not be created", stepName), cause);
		this.stepName = stepName;
	}

}
