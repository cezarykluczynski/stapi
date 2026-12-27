package com.cezarykluczynski.stapi.etl.common.service.step.fix.repeat;

import com.cezarykluczynski.stapi.etl.common.service.step.check.difference.StepDifferences;
import com.cezarykluczynski.stapi.etl.common.service.step.check.difference.StepDifferencesFinder;
import com.cezarykluczynski.stapi.etl.common.service.step.check.snapshot.ReleaseSnapshotProvider;
import com.cezarykluczynski.stapi.etl.common.service.step.fix.FixTask;
import com.cezarykluczynski.stapi.etl.common.service.step.fix.sandbox.BuildResult;
import com.cezarykluczynski.stapi.etl.common.service.step.fix.sandbox.SandboxBuild;
import com.cezarykluczynski.stapi.etl.common.service.step.fix.sandbox.SandboxResult;
import com.cezarykluczynski.stapi.etl.configuration.job.headless.HeadlessEtlRunner;
import com.cezarykluczynski.stapi.etl.configuration.job.properties.StepToStepPropertiesProvider;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Runs the stopped step again in the sandbox, from the checkpoint before it or before an earlier step, and compares the data with the release.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class StepRepeater {

	private static final String ORIGINAL_APPLICATION = "original.war";
	private static final String CHANGED_APPLICATION = "changed.war";
	private static final int MAX_ERROR_LINES = 20;
	private static final Set<Integer> SUCCESSFUL = Set.of(HeadlessEtlRunner.EXIT_CODE_COMPLETED, HeadlessEtlRunner.EXIT_CODE_STEPS_REMAINING);

	private final StepToStepPropertiesProvider stepToStepPropertiesProvider;
	private final SandboxBuild sandboxBuild;
	private final SandboxDatabase sandboxDatabase;
	private final SandboxSourceData sandboxSourceData;
	private final SandboxApplication sandboxApplication;
	private final StepDifferencesFinder stepDifferencesFinder;
	private final ReleaseSnapshotProvider releaseSnapshotProvider;
	private final RepeatLogReader repeatLogReader;

	private final Map<String, StepRepeat> originalRepeats = new HashMap<>();

	/**
	 * Has to be called before anything is changed in the workspace.
	 */
	public void buildOriginal() {
		BuildResult buildResult = sandboxBuild.buildApplication(ORIGINAL_APPLICATION);
		if (!buildResult.successful()) {
			throw new IllegalStateException("The application could not be built before any change: " + buildResult.problems());
		}
	}

	/**
	 * With the code as it was when the check stopped the run. Runs only once for each first step.
	 */
	public StepRepeat repeatOriginal(FixTask fixTask, String firstStep) {
		StepRepeat stepRepeat = originalRepeats.get(firstStep);
		if (stepRepeat == null) {
			stepRepeat = repeat(ORIGINAL_APPLICATION, fixTask, firstStep);
			originalRepeats.put(firstStep, stepRepeat);
		}
		return stepRepeat;
	}

	/**
	 * With the changes of Claude.
	 */
	public StepRepeat repeatChanged(FixTask fixTask, String firstStep) {
		BuildResult buildResult = sandboxBuild.buildApplication(CHANGED_APPLICATION);
		return buildResult.successful() ? repeat(CHANGED_APPLICATION, fixTask, firstStep)
				: createFailure(firstStep, buildResult.problems(), false, List.of());
	}

	private StepRepeat repeat(String applicationFile, FixTask fixTask, String firstStep) {
		String stepName = fixTask.check().stepName();
		int firstStepOrder = stepToStepPropertiesProvider.provide().get(firstStep).getOrder();
		log.info("Repeating {} to {} with {}.", firstStep, stepName, applicationFile);
		sandboxApplication.stopServer();
		sandboxDatabase.restoreBefore(firstStepOrder);
		sandboxSourceData.restore();
		SandboxResult sandboxResult = sandboxApplication.runSteps(applicationFile, fixTask.check().stepOrder() - firstStepOrder + 1);
		if (sandboxResult.exitCode() == null || !SUCCESSFUL.contains(sandboxResult.exitCode())) {
			boolean stepFailed = Objects.equals(sandboxResult.exitCode(), HeadlessEtlRunner.EXIT_CODE_STEP_FAILED);
			if (stepFailed) {
				// for the tools, which show what the step had saved until then
				sandboxApplication.startServer(applicationFile);
			}
			return createFailure(firstStep, describeFailure(sandboxResult), stepFailed, sandboxResult.output());
		}
		sandboxApplication.startServer(applicationFile);
		StepDifferences stepDifferences = stepDifferencesFinder.find(stepName, releaseSnapshotProvider.provideVersion());
		return new StepRepeat(firstStep, null, false, stepDifferences.differences(), repeatLogReader.countPatterns(sandboxResult.output()),
				sandboxResult.output());
	}

	private static String describeFailure(SandboxResult sandboxResult) {
		if (sandboxResult.exitCode() == null) {
			return "The step did not finish in time.";
		}
		List<String> errors = sandboxResult.output().stream().filter(line -> line.contains(" ERROR ") || line.contains("Caused by: ")).toList();
		return String.format("The ETL stopped with exit code %d. Last errors:%n%s", sandboxResult.exitCode(),
				String.join("\n", errors.subList(Math.max(0, errors.size() - MAX_ERROR_LINES), errors.size())));
	}

	private static StepRepeat createFailure(String firstStep, String failure, boolean stepFailed, List<String> log) {
		return new StepRepeat(firstStep, failure, stepFailed, List.of(), Map.of(), log);
	}

}
