package com.cezarykluczynski.stapi.etl.common.service.step.fix.repeat;

import com.cezarykluczynski.stapi.etl.common.service.step.check.compare.Difference;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Result of running a step again.
 *
 * @param firstStep the first step that ran, as the problem can come from the ones before
 * @param failure why the step could not be compared with the release, null when it could
 * @param stepFailed whether a step failed, and not something else, like the build
 * @param differences new differences to the release, as in a check
 * @param log everything that was logged
 */
public record StepRepeat(String firstStep, String failure, boolean stepFailed, List<Difference> differences,
		Map<String, Integer> logPatterns, List<String> log) {

	public StepRepeat {
		differences = List.copyOf(differences);
		logPatterns = Collections.unmodifiableMap(new TreeMap<>(logPatterns));
		log = List.copyOf(log);
	}

}
