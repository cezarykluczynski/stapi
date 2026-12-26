package com.cezarykluczynski.stapi.etl.common.service.step.fix.proof;

import com.cezarykluczynski.stapi.etl.common.service.step.check.compare.Difference;
import com.cezarykluczynski.stapi.etl.common.service.step.check.compare.DifferenceKind;
import com.cezarykluczynski.stapi.etl.common.service.step.check.investigation.StepInvestigation;
import com.cezarykluczynski.stapi.etl.common.service.step.fix.FixTask;
import com.cezarykluczynski.stapi.etl.common.service.step.fix.repeat.StepRepeat;
import com.cezarykluczynski.stapi.etl.common.service.step.fix.repeat.StepRepeater;
import com.cezarykluczynski.stapi.etl.common.service.step.fix.sandbox.BuildResult;
import com.cezarykluczynski.stapi.etl.common.service.step.fix.sandbox.SandboxBuild;
import com.cezarykluczynski.stapi.etl.common.service.step.fix.workspace.FixWorkspace;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Decides whether a change corrects the problem, without asking Claude: tests and static checks pass, the problem appears without the change and
 * is gone with it, and nothing is lost elsewhere.
 */
@Service
@RequiredArgsConstructor
public class FixProver {

	private static final int EXAMPLES = 20;
	private static final Set<DifferenceKind> LOSSES = Set.of(DifferenceKind.RECORD_REMOVED, DifferenceKind.LINK_LOST, DifferenceKind.VALUE_LOST);

	private final FixWorkspace fixWorkspace;
	private final SandboxBuild sandboxBuild;
	private final StepRepeater stepRepeater;

	/**
	 * @param firstStep the step to start from, the stopped one or one before it
	 * @param excludedGroups ids of differences and log messages that Claude left as they are, with a reason
	 */
	public FixProof prove(FixTask fixTask, String firstStep, Set<String> excludedGroups) {
		List<Difference> expectedDifferences = fixTask.findDifferences(excludedGroups);
		List<StepInvestigation.LogMessage> expectedLogMessages = fixTask.findLogMessages(excludedGroups);
		String buildProblem = expectedDifferences.isEmpty() && expectedLogMessages.isEmpty() ? "Nothing is left to correct." : findBuildProblem();
		if (buildProblem != null) {
			return FixProof.ofProblem(firstStep, buildProblem);
		}
		StepRepeat original = stepRepeater.repeatOriginal(fixTask, firstStep);
		if (original.failure() != null) {
			return FixProof.ofProblem(firstStep, "The step could not be repeated without your change. " + original.failure());
		}
		if (original.differences().stream().noneMatch(expectedDifferences::contains)
				&& expectedLogMessages.stream().noneMatch(logMessage -> isTooFrequent(logMessage, original))) {
			return FixProof.ofProblem(firstStep, String.format("Starting from %s, the problem does not appear without your change either, so this "
					+ "proves nothing. If it depends on an earlier step in the same process, submit again with that step as first_step.", firstStep));
		}
		StepRepeat changed = stepRepeater.repeatChanged(fixTask, firstStep);
		if (changed.failure() != null) {
			return FixProof.ofProblem(firstStep, "The step could not be repeated with your change. " + changed.failure());
		}
		return compare(expectedDifferences, expectedLogMessages, original, changed);
	}

	private String findBuildProblem() {
		if (fixWorkspace.getChangedFiles().isEmpty()) {
			return "Nothing is changed.";
		}
		List<String> modules = fixWorkspace.getChangedFiles().stream().map(file -> file.substring(0, file.indexOf('/'))).distinct().toList();
		BuildResult staticChecks = sandboxBuild.runStaticChecks(modules);
		if (!staticChecks.successful()) {
			return "Static checks failed.\n" + staticChecks.problems();
		}
		return modules.stream()
				.map(module -> sandboxBuild.test(module, List.of()))
				.filter(tests -> !tests.successful())
				.map(tests -> "Tests failed.\n" + tests.problems())
				.findFirst()
				.orElse(null);
	}

	private static FixProof compare(List<Difference> expectedDifferences, List<StepInvestigation.LogMessage> expectedLogMessages, StepRepeat original,
			StepRepeat changed) {
		List<String> problems = new ArrayList<>();
		List<Difference> remaining = subtract(expectedDifferences, subtract(expectedDifferences, changed.differences()));
		addProblem(problems, "These differences are still there", remaining);
		List<Difference> otherChanges = subtract(changed.differences(), original.differences(), expectedDifferences);
		addProblem(problems, "Your change lost this", otherChanges.stream().filter(difference -> LOSSES.contains(difference.kind())).toList());
		expectedLogMessages.stream()
				.filter(logMessage -> isTooFrequent(logMessage, changed))
				.forEach(logMessage -> problems.add(String.format("%s is still logged.", logMessage.id())));
		return new FixProof(problems, changed.firstStep(), expectedDifferences.size() - remaining.size(), otherChanges,
				subtract(original.differences(), changed.differences(), expectedDifferences));
	}

	@SafeVarargs
	private static List<Difference> subtract(List<Difference> differences, List<Difference>... subtracted) {
		Set<Difference> result = new LinkedHashSet<>(differences);
		for (List<Difference> list : subtracted) {
			list.forEach(result::remove);
		}
		return List.copyOf(result);
	}

	private static void addProblem(List<String> problems, String description, List<Difference> differences) {
		if (!differences.isEmpty()) {
			problems.add(differences.stream()
					.limit(EXAMPLES)
					.map(DifferenceFormatter::format)
					.collect(Collectors.joining("\n", String.format("%s, %d in total:%n", description, differences.size()), "")));
		}
	}

	private static boolean isTooFrequent(StepInvestigation.LogMessage logMessage, StepRepeat stepRepeat) {
		return stepRepeat.logPatterns().getOrDefault(logMessage.level() + " " + logMessage.message(), 0) > logMessage.previousCount();
	}

}
