package com.cezarykluczynski.stapi.etl.common.service.step.check;

import com.cezarykluczynski.stapi.etl.common.service.step.check.compare.Difference;
import com.cezarykluczynski.stapi.etl.common.service.step.check.investigation.InvestigationReport;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

/**
 * Everything about the check of one step, saved as JSON. Checks of later steps read the differences, and the next run reads the log patterns.
 * For a step that failed, and so was not checked, it has the error instead; the check replaces it once the step has run.
 *
 * @param stopsEtl whether the run ends here, without a checkpoint of this step
 * @param report null when the step was not investigated
 * @param failure why the step was not investigated, null when it was, or when there was nothing to investigate; the error of a failed step
 * @param logPatterns warnings and errors with their counts
 * @param cost USD
 */
public record StepCheckResult(int formatVersion, String stepName, int stepOrder, boolean stopsEtl, InvestigationReport report, String failure,
		List<Difference> differences, int setAsideCount, Map<String, Integer> logPatterns, int requests, double cost) {

	public static final int FORMAT_VERSION = 1;

	public StepCheckResult {
		differences = differences == null ? List.of() : List.copyOf(differences);
		logPatterns = Collections.unmodifiableMap(new TreeMap<>(Objects.requireNonNullElse(logPatterns, Map.of())));
	}

	public static StepCheckResult ofFailedStep(String stepName, int stepOrder, String error, Map<String, Integer> logPatterns) {
		return new StepCheckResult(FORMAT_VERSION, stepName, stepOrder, true, null, error, List.of(), 0, logPatterns, 0, 0);
	}

	/**
	 * @return whether the step itself failed, and not its check
	 */
	public boolean stepFailed() {
		return stopsEtl && report == null;
	}

	public static String createFileName(int stepOrder, String stepName) {
		return String.format("step_%02d_%s.check.json", stepOrder, stepName);
	}

}
