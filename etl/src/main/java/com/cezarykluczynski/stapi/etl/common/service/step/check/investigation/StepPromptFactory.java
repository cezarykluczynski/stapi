package com.cezarykluczynski.stapi.etl.common.service.step.check.investigation;

import com.cezarykluczynski.stapi.etl.common.service.step.check.compare.Difference;
import com.cezarykluczynski.stapi.etl.common.service.step.check.compare.DifferenceGroup;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

import java.util.stream.Collectors;

/**
 * Writes the message with which the investigation of a step starts.
 */
@Service
public class StepPromptFactory {

	private static final int EXAMPLES = 5;
	private static final int MAX_VALUE_LENGTH = 200;
	private static final String NONE = "none";
	private static final String NEW_LINE = "\n";

	@SuppressFBWarnings("VA_FORMAT_STRING_USES_NEWLINE")
	public String create(StepInvestigation stepInvestigation, String releaseUrl) {
		return String.format("""
				Step %d of %d: %s
				Compared with: %s, version %s, data from %s
				Code: commit %s
				Steps run in this process so far: %s to %s

				Pages read: %d
				Records saved: %d (release: %s)
				Validation: %s

				DIFFERENCES
				%s

				SET ASIDE
				%d differences, made by later steps or already reported by the checks of earlier ones

				NEW LOG MESSAGES
				%s

				Investigate this step and submit the report.""",
				stepInvestigation.stepOrder(), stepInvestigation.stepCount(), stepInvestigation.stepName(),
				releaseUrl, stepInvestigation.releaseVersion(), stepInvestigation.releaseDate(),
				stepInvestigation.commit(),
				stepInvestigation.firstStepOfProcess(), stepInvestigation.stepName(),
				stepInvestigation.readCount(),
				stepInvestigation.writeCount(), stepInvestigation.releaseCount() == null ? "does not apply" : stepInvestigation.releaseCount(),
				stepInvestigation.validationOutcome(),
				orNone(stepInvestigation.differenceGroups().stream().map(StepPromptFactory::describe).collect(Collectors.joining(NEW_LINE))),
				stepInvestigation.setAsideCount(),
				orNone(stepInvestigation.logMessages().stream().map(StepPromptFactory::describe).collect(Collectors.joining(NEW_LINE))));
	}

	private static String listed(String value) {
		return value == null ? "" : ", " + value;
	}

	private static String orNone(String text) {
		return text.isEmpty() ? NONE : text;
	}

	private static String describe(DifferenceGroup differenceGroup) {
		return String.format("%s  %s%s: %s%s, %d records", differenceGroup.id(), differenceGroup.entityType(), listed(differenceGroup.field()),
				differenceGroup.kind(), listed(differenceGroup.transition()), differenceGroup.differences().size())
				+ differenceGroup.differences().stream()
				.limit(EXAMPLES)
				.map(difference -> NEW_LINE + "    " + describe(difference))
				.collect(Collectors.joining());
	}

	private static String describe(Difference difference) {
		if (difference.field() == null) {
			return difference.name();
		}
		return String.format("%s: %s -> %s", difference.name(), abbreviate(difference.oldValue()), abbreviate(difference.newValue()));
	}

	private static String describe(StepInvestigation.LogMessage logMessage) {
		return String.format("%s  %s, %d times (previous run: %d): %s", logMessage.id(), logMessage.level(), logMessage.count(),
				logMessage.previousCount(), abbreviate(logMessage.message()));
	}

	private static String abbreviate(String value) {
		return value == null ? "empty" : StringUtils.abbreviate(value, MAX_VALUE_LENGTH);
	}

}
