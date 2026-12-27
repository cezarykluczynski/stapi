package com.cezarykluczynski.stapi.etl.common.service.step.fix.claude;

import com.cezarykluczynski.stapi.etl.common.service.step.check.compare.Difference;
import com.cezarykluczynski.stapi.etl.common.service.step.check.compare.DifferenceGroup;
import com.cezarykluczynski.stapi.etl.common.service.step.check.investigation.InvestigationReport;
import com.cezarykluczynski.stapi.etl.common.service.step.check.investigation.StepInvestigation;
import com.cezarykluczynski.stapi.etl.common.service.step.fix.FixTask;
import com.cezarykluczynski.stapi.etl.common.service.step.fix.proof.DifferenceFormatter;
import com.cezarykluczynski.stapi.etl.common.service.step.fix.repeat.StepRepeat;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Writes the message with which the correction of a step starts.
 */
@Service
public class FixPromptFactory {

	private static final int EXAMPLES = 20;
	private static final String NEW_LINE = "\n";
	private static final String NONE = "none";

	/**
	 * @param original the step, repeated without changes
	 */
	public String create(FixTask fixTask, String commit, StepRepeat original) {
		List<String> sections = new ArrayList<>();
		sections.add(String.format("Step %d of %d: %s, %s%nCode: commit %s", fixTask.check().stepOrder(), fixTask.stepInvestigation().stepCount(),
				fixTask.check().stepName(), fixTask.stepFailed() ? "failed with an error" : "stopped by its check", commit));
		sections.addAll(fixTask.stepFailed() ? describeFailedStep(fixTask, original) : describeCheck(fixTask, original));
		sections.add("Correct the problem and submit the change, or explain why none is right.");
		return String.join("\n\n", sections);
	}

	private static List<String> describeFailedStep(FixTask fixTask, StepRepeat original) {
		String logMessages = fixTask.stepInvestigation().logMessages().stream()
				.map(FixPromptFactory::describe)
				.collect(Collectors.joining(NEW_LINE));
		return List.of("ERROR IN THE RUN, WITH ITS CAUSE FIRST\n" + fixTask.check().failure(),
				"WARNINGS AND ERRORS THAT THE PREVIOUS RUN DID NOT HAVE\n" + StringUtils.defaultIfEmpty(logMessages, NONE),
				"REPEATED WITHOUT CHANGES\nThe step ran again alone, from the checkpoint before it, in a new process and with the same pages. "
						+ original.failure() + "\nThe tools show the log of this repetition, and the data that the step had saved until then. "
						+ "It was not compared with the release.");
	}

	private static List<String> describeCheck(FixTask fixTask, StepRepeat original) {
		InvestigationReport report = fixTask.check().report();
		return List.of(
				"REPORT OF THE CHECK\n" + report.summary(),
				"FINDINGS TO CORRECT\n" + fixTask.findCorrectable().stream()
						.map(finding -> describe(finding, fixTask.stepInvestigation()))
						.collect(Collectors.joining(NEW_LINE)),
				"FINDINGS THAT NEED NO CHANGE\n" + describeOthers(report),
				"REPEATED WITHOUT CHANGES\n" + describeRepeat(fixTask, original));
	}

	private static String describe(InvestigationReport.Finding finding, StepInvestigation stepInvestigation) {
		StringBuilder text = new StringBuilder(describe(finding));
		for (DifferenceGroup differenceGroup : stepInvestigation.differenceGroups()) {
			if (finding.groups().contains(differenceGroup.id())) {
				text.append(String.format("%n  %s, %d records:", differenceGroup.id(), differenceGroup.differences().size()));
				differenceGroup.differences().stream()
						.limit(EXAMPLES)
						.forEach(difference -> text.append("\n    ").append(DifferenceFormatter.format(difference)));
			}
		}
		stepInvestigation.logMessages().stream()
				.filter(logMessage -> finding.groups().contains(logMessage.id()))
				.forEach(logMessage -> text.append(NEW_LINE).append("  ").append(describe(logMessage)));
		return text.toString();
	}

	private static String describe(StepInvestigation.LogMessage logMessage) {
		return String.format("%s, %s, %d times: %s", logMessage.id(), logMessage.level(), logMessage.count(), logMessage.message());
	}

	private static String describe(InvestigationReport.Finding finding) {
		return String.format("%s, %s: %s", String.join(", ", finding.groups()), finding.cause(), finding.explanation());
	}

	private static String describeOthers(InvestigationReport report) {
		String others = report.findings().stream()
				.filter(finding -> !finding.needsCodeChange())
				.map(FixPromptFactory::describe)
				.collect(Collectors.joining(NEW_LINE));
		return StringUtils.defaultIfEmpty(others, NONE);
	}

	private static String describeRepeat(FixTask fixTask, StepRepeat original) {
		List<Difference> expected = fixTask.findDifferences(Set.of());
		long found = expected.stream().filter(original.differences()::contains).count();
		return String.format("The step ran again alone, from the checkpoint before it and in a new process. %d of the %d differences to correct "
				+ "appeared again. The tools show the data and the log of this repetition.", found, expected.size());
	}

}
