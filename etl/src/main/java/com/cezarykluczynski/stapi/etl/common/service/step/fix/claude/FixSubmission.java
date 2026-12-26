package com.cezarykluczynski.stapi.etl.common.service.step.fix.claude;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

/**
 * @param firstStep null when the stopped step can be repeated alone
 * @param notCorrected findings that Claude left as they are
 */
public record FixSubmission(String title, String description, @JsonProperty("first_step") String firstStep,
		@JsonProperty("not_corrected") List<NotCorrected> notCorrected) {

	public FixSubmission {
		notCorrected = notCorrected == null ? List.of() : List.copyOf(notCorrected);
	}

	public record NotCorrected(String group, String reason) {
	}

}
