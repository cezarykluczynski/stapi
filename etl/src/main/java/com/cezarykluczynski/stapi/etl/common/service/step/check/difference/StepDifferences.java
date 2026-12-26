package com.cezarykluczynski.stapi.etl.common.service.step.check.difference;

import com.cezarykluczynski.stapi.etl.common.service.step.check.compare.Difference;

import java.util.List;
import java.util.Map;

/**
 * @param differences new ones, which no earlier check has reported
 * @param setAsideCount differences that later steps are expected to remove, or that earlier checks have reported
 * @param releaseCount number of records in the release of the types that the step creates, null when it creates none
 * @param checksums state of the tables that was compared
 */
public record StepDifferences(List<Difference> differences, int setAsideCount, Integer releaseCount, Map<String, String> checksums) {

	public StepDifferences {
		differences = List.copyOf(differences);
		checksums = Map.copyOf(checksums);
	}

}
