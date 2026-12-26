package com.cezarykluczynski.stapi.etl.common.service.step.check.investigation;

/**
 * @param report null when the investigation did not end with a report
 * @param failure why there is no report, null when there is one
 * @param cost USD
 */
public record InvestigationResult(InvestigationReport report, String failure, int requests, double cost) {

	static InvestigationResult ofReport(InvestigationReport report, int requests, double cost) {
		return new InvestigationResult(report, null, requests, cost);
	}

	public static InvestigationResult ofFailure(String failure, int requests, double cost) {
		return new InvestigationResult(null, failure, requests, cost);
	}

}
