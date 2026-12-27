package com.cezarykluczynski.stapi.etl.common.service.step.fix;

import com.cezarykluczynski.stapi.etl.common.service.step.check.StepCheckResult;
import com.cezarykluczynski.stapi.etl.common.service.step.check.compare.Difference;
import com.cezarykluczynski.stapi.etl.common.service.step.check.compare.DifferenceGroup;
import com.cezarykluczynski.stapi.etl.common.service.step.check.investigation.InvestigationReport;
import com.cezarykluczynski.stapi.etl.common.service.step.check.investigation.StepInvestigation;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * What has to be corrected.
 *
 * @param check the one that stopped the run, or the error of the step that failed
 * @param stepInvestigation the same groups of differences and log messages that the report of the check refers to
 */
public record FixTask(StepCheckResult check, StepInvestigation stepInvestigation) {

	public boolean stepFailed() {
		return check.stepFailed();
	}

	/**
	 * @return findings that a change in the code would correct
	 */
	public List<InvestigationReport.Finding> findCorrectable() {
		return stepFailed() ? List.of() : check.report().findings().stream().filter(InvestigationReport.Finding::needsCodeChange).toList();
	}

	/**
	 * @param excludedGroups ids of groups that are left as they are
	 */
	public List<Difference> findDifferences(Set<String> excludedGroups) {
		Set<String> groups = findGroups(excludedGroups);
		return stepInvestigation.differenceGroups().stream()
				.filter(differenceGroup -> groups.contains(differenceGroup.id()))
				.map(DifferenceGroup::differences)
				.flatMap(List::stream)
				.toList();
	}

	/**
	 * @param excludedGroups ids of messages that are left as they are
	 */
	public List<StepInvestigation.LogMessage> findLogMessages(Set<String> excludedGroups) {
		Set<String> groups = findGroups(excludedGroups);
		return stepInvestigation.logMessages().stream().filter(logMessage -> groups.contains(logMessage.id())).toList();
	}

	private Set<String> findGroups(Set<String> excludedGroups) {
		return findCorrectable().stream()
				.flatMap(finding -> finding.groups().stream())
				.filter(group -> !excludedGroups.contains(group))
				.collect(Collectors.toSet());
	}

}
