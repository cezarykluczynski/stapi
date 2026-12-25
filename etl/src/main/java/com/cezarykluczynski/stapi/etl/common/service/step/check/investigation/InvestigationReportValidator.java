package com.cezarykluczynski.stapi.etl.common.service.step.check.investigation;

import com.cezarykluczynski.stapi.etl.common.service.step.check.compare.DifferenceGroup;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Finds what is missing or contradictory in a report, so that Claude can correct it.
 */
@Service
public class InvestigationReportValidator {

	/**
	 * @return problems, empty when the report can be accepted
	 */
	public List<String> validate(InvestigationReport report, StepInvestigation stepInvestigation) {
		List<String> problems = new ArrayList<>();
		if (StringUtils.isBlank(report.summary()) || report.verdict() == null) {
			problems.add("The report needs a summary and a verdict.");
		}
		problems.addAll(validateGroups(report, stepInvestigation));
		report.findings().forEach(finding -> problems.addAll(validateFinding(finding, report.verdict())));
		return problems;
	}

	private static List<String> validateGroups(InvestigationReport report, StepInvestigation stepInvestigation) {
		Set<String> expectedGroups = new LinkedHashSet<>();
		stepInvestigation.differenceGroups().stream().map(DifferenceGroup::id).forEach(expectedGroups::add);
		stepInvestigation.logMessages().stream().map(StepInvestigation.LogMessage::id).forEach(expectedGroups::add);
		Set<String> reportedGroups = new LinkedHashSet<>();
		report.findings().forEach(finding -> reportedGroups.addAll(finding.groups()));
		List<String> problems = new ArrayList<>();
		expectedGroups.stream()
				.filter(group -> !reportedGroups.contains(group))
				.forEach(group -> problems.add(String.format("No finding explains %s.", group)));
		reportedGroups.stream()
				.filter(group -> !expectedGroups.contains(group))
				.forEach(group -> problems.add(String.format("There is no group %s.", group)));
		return problems;
	}

	private static List<String> validateFinding(InvestigationReport.Finding finding, InvestigationReport.Verdict verdict) {
		List<String> problems = new ArrayList<>();
		String name = "The finding for " + String.join(", ", finding.groups());
		if (finding.cause() == null || finding.data() == null || StringUtils.isBlank(finding.explanation())) {
			problems.add(name + " needs a cause, data and an explanation.");
		}
		if (finding.needsCodeChange() && finding.data() == InvestigationReport.Data.RIGHT) {
			problems.add(name + " says that the data is right, but also that a change in the code would correct it.");
		}
		boolean explainedAndRight = finding.data() == InvestigationReport.Data.RIGHT && finding.cause() != InvestigationReport.Cause.UNEXPLAINED;
		if (verdict == InvestigationReport.Verdict.OK && !explainedAndRight) {
			problems.add(name + " does not fit the verdict OK, which is for explained and right data only.");
		}
		return problems;
	}

}
