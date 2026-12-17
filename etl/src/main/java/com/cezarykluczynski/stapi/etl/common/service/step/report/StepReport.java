package com.cezarykluczynski.stapi.etl.common.service.step.report;

import com.cezarykluczynski.stapi.etl.configuration.job.success.StepValidation;

import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Machine-readable counterpart of what is logged after each step, serialized to JSON. Field names are a contract with the tools
 * that read the reports: adding fields is fine, renaming or removing them needs a new format version.
 *
 * @param failures exceptions that made the step fail, with their causes
 * @param diff null when the step did not complete, or when one of the compared APIs could not be read
 * @param stopsEtl whether the next step will not run because of this one's failure or validation
 * @param pageFetches counters from PageFetchStatistics by event name
 * @param wikiMillis time spent on wiki requests, including the wait between them
 */
public record StepReport(int formatVersion, String stepName, Integer stepOrder, String status, Instant startedAt, Instant finishedAt,
		long readCount, long writeCount, List<String> failures, Diff diff, StepValidation validation, boolean stopsEtl,
		Map<String, Long> pageFetches, long wikiMillis) {

	public static final int FORMAT_VERSION = 1;

	public StepReport {
		failures = List.copyOf(failures);
		// keeps the order, so that reports can be compared as text
		pageFetches = Collections.unmodifiableMap(new LinkedHashMap<>(pageFetches));
	}

	/**
	 * @param previousVersionUrl API the step's entities were compared with
	 * @param removedNames names only the previous version has
	 * @param addedNames names only the current version has
	 */
	public record Diff(String previousVersionUrl, int previousCount, int currentCount, List<String> removedNames, List<String> addedNames) {

		public Diff {
			removedNames = List.copyOf(removedNames);
			addedNames = List.copyOf(addedNames);
		}

	}

}
