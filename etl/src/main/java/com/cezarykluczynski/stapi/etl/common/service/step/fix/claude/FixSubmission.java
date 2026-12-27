package com.cezarykluczynski.stapi.etl.common.service.step.fix.claude;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

/**
 * @param firstStep null when the stopped step can be repeated alone
 * @param lossesExplained only for a step that failed: whether the description explains what is lost, compared with the release
 * @param notCorrected findings that Claude left as they are
 */
public record FixSubmission(String title, String description, @JsonProperty("first_step") String firstStep,
		@JsonProperty("losses_explained") Boolean lossesExplained,
		@JsonProperty("not_corrected") List<NotCorrected> notCorrected) {

	public FixSubmission {
		// usually left out
		lossesExplained = Boolean.TRUE.equals(lossesExplained);
		notCorrected = notCorrected == null ? List.of() : List.copyOf(notCorrected);
	}

	public record NotCorrected(String group, String reason) {
	}

}
