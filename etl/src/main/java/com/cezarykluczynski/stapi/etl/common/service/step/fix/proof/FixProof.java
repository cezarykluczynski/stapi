package com.cezarykluczynski.stapi.etl.common.service.step.fix.proof;

import com.cezarykluczynski.stapi.etl.common.service.step.check.compare.Difference;

import java.util.List;

/**
 * @param problems why the change is not good enough, empty when it is proven
 * @param firstStep the first step that was repeated
 * @param correctedCount number of differences that are gone, out of those that had to be corrected
 * @param otherChanges differences to the release that the change made in other records or fields
 * @param otherCorrections differences that are also gone, although the check did not ask for it
 */
public record FixProof(List<String> problems, String firstStep, int correctedCount, List<Difference> otherChanges,
		List<Difference> otherCorrections) {

	public FixProof {
		problems = List.copyOf(problems);
		otherChanges = List.copyOf(otherChanges);
		otherCorrections = List.copyOf(otherCorrections);
	}

	static FixProof ofProblem(String firstStep, String problem) {
		return new FixProof(List.of(problem), firstStep, 0, List.of(), List.of());
	}

	public boolean successful() {
		return problems.isEmpty();
	}

}
