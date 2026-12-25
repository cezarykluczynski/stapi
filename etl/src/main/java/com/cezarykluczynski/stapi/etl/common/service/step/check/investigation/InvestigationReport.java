package com.cezarykluczynski.stapi.etl.common.service.step.check.investigation;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

/**
 * Report that Claude submits. Field names are those of the tool submit_report in step-check/tools.json.
 */
public record InvestigationReport(String summary, Verdict verdict, List<Finding> findings) {

	public InvestigationReport {
		findings = findings == null ? List.of() : List.copyOf(findings);
	}

	/**
	 * A problem that a change in the code would correct stops the run, however small it is, and whatever the verdict.
	 */
	public boolean stopsEtl() {
		return verdict == Verdict.SERIOUS || needsCodeChange();
	}

	public boolean needsCodeChange() {
		return findings.stream().anyMatch(Finding::needsCodeChange);
	}

	public enum Verdict {
		OK, ATTENTION, SERIOUS
	}

	public enum Cause {
		WIKI_EDIT, WIKI_STRUCTURE, CODE_CHANGE, CODE_PROBLEM, RELEASE_PROBLEM, SOURCE_PROBLEM, UNEXPLAINED
	}

	public enum Data {
		RIGHT, WRONG, UNKNOWN
	}

	/**
	 * @param groups ids of difference groups and log messages
	 * @param data whether the data of the current run is right
	 * @param needsCodeChange whether a change in the code would correct the data
	 */
	public record Finding(List<String> groups, Cause cause, Data data, @JsonProperty("code_change") boolean needsCodeChange, String explanation,
			@JsonProperty("records_checked") int recordsChecked) {

		public Finding {
			groups = groups == null ? List.of() : List.copyOf(groups);
		}

	}

}
