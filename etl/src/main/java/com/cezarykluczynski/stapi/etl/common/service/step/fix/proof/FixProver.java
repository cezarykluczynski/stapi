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
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Decides whether a change corrects the problem, without asking Claude: tests and static checks pass, the problem appears without the change and
 * is gone with it, and nothing is lost elsewhere. For a step that failed there is no data without the change to compare with, so whatever is lost
 * compared with the release has to be explained.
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
	 * By first step and change, as the same change can be submitted again with another explanation.
	 */
	private final Map<String, StepRepeat> finishedRepeats = new HashMap<>();

	/**
	 * @param firstStep the step to start from, the stopped one or one before it
	 * @param excludedGroups ids of differences and log messages that Claude left as they are, with a reason
	 * @param lossesExplained whether Claude explained what is lost compared with the release, only for a step that failed
	 */
	public FixProof prove(FixTask fixTask, String firstStep, Set<String> excludedGroups, boolean lossesExplained) {
		Expected expected = new Expected(fixTask.stepFailed(), fixTask.findDifferences(excludedGroups), fixTask.findLogMessages(excludedGroups));
		if (expected.isEmpty()) {
			return FixProof.ofProblem(firstStep, "Nothing is left to correct.");
		}
		String change = firstStep + fixWorkspace.createPatch();
		if (!finishedRepeats.containsKey(change)) {
			String problem = repeat(fixTask, firstStep, expected, change);
			if (problem != null) {
				return FixProof.ofProblem(firstStep, problem);
			}
		}
		StepRepeat changed = finishedRepeats.get(change);
		return fixTask.stepFailed() ? compareWithRelease(changed, lossesExplained)
				: compare(expected.differences(), expected.logMessages(), stepRepeater.repeatOriginal(fixTask, firstStep), changed);
	}

	/**
	 * @return why the change cannot be compared, null when both repeats are finished
	 */
	private String repeat(FixTask fixTask, String firstStep, Expected expected, String change) {
		String buildProblem = findBuildProblem();
		if (buildProblem != null) {
			return buildProblem;
		}
		StepRepeat original = stepRepeater.repeatOriginal(fixTask, firstStep);
		if (!expected.appearsIn(original)) {
			return describeMissingProblem(firstStep, original);
		}
		StepRepeat changed = stepRepeater.repeatChanged(fixTask, firstStep);
		if (changed.failure() != null) {
			return "The step could not be repeated with your change. " + changed.failure();
		}
		finishedRepeats.put(change, changed);
		return null;
	}

	private static String describeMissingProblem(String firstStep, StepRepeat original) {
		if (original.failure() != null) {
			return "The step could not be repeated without your change. " + original.failure();
		}
		return String.format("Starting from %s, the problem does not appear without your change either, so this proves nothing. If it depends on an "
				+ "earlier step in the same process, submit again with that step as first_step.", firstStep);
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

	private static FixProof compareWithRelease(StepRepeat changed, boolean lossesExplained) {
		List<String> problems = new ArrayList<>();
		List<Difference> losses = findLosses(changed.differences());
		if (!lossesExplained) {
			addProblem(problems, "The step finishes with your change. Compared with the release, this is lost, and nobody has looked at it yet. Find "
					+ "out why. Correct what our code causes, explain the rest in the description, and submit again with losses_explained. Lost",
					losses);
		}
		// the maintainer has to see the losses first
		List<Difference> otherChanges = new ArrayList<>(losses);
		otherChanges.addAll(subtract(changed.differences(), losses));
		return new FixProof(problems, changed.firstStep(), 0, otherChanges, List.of());
	}

	private static List<Difference> findLosses(List<Difference> differences) {
		return differences.stream().filter(difference -> LOSSES.contains(difference.kind())).toList();
	}

	private static FixProof compare(List<Difference> expectedDifferences, List<StepInvestigation.LogMessage> expectedLogMessages, StepRepeat original,
			StepRepeat changed) {
		List<String> problems = new ArrayList<>();
		List<Difference> remaining = subtract(expectedDifferences, subtract(expectedDifferences, changed.differences()));
		addProblem(problems, "These differences are still there", remaining);
		List<Difference> otherChanges = subtract(changed.differences(), original.differences(), expectedDifferences);
		addProblem(problems, "Your change lost this", findLosses(otherChanges));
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

	/**
	 * What has to be gone with the change.
	 */
	private record Expected(boolean stepFailed, List<Difference> differences, List<StepInvestigation.LogMessage> logMessages) {

		private boolean isEmpty() {
			return !stepFailed && differences.isEmpty() && logMessages.isEmpty();
		}

		private boolean appearsIn(StepRepeat stepRepeat) {
			if (stepFailed) {
				return stepRepeat.stepFailed();
			}
			return stepRepeat.differences().stream().anyMatch(differences::contains)
					|| logMessages.stream().anyMatch(logMessage -> isTooFrequent(logMessage, stepRepeat));
		}

	}

}
