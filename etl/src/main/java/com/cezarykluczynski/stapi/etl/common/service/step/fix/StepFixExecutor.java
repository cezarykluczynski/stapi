package com.cezarykluczynski.stapi.etl.common.service.step.fix;

import com.cezarykluczynski.stapi.etl.common.service.step.check.investigation.StepInvestigation;
import com.cezarykluczynski.stapi.etl.common.service.step.fix.claude.FixOutcome;
import com.cezarykluczynski.stapi.etl.common.service.step.fix.claude.FixPromptFactory;
import com.cezarykluczynski.stapi.etl.common.service.step.fix.claude.StepFixer;
import com.cezarykluczynski.stapi.etl.common.service.step.fix.proof.FixProof;
import com.cezarykluczynski.stapi.etl.common.service.step.fix.repeat.StepRepeat;
import com.cezarykluczynski.stapi.etl.common.service.step.fix.repeat.StepRepeater;
import com.cezarykluczynski.stapi.etl.common.service.step.fix.workspace.FixWorkspace;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Set;

/**
 * After a check or a failed step has stopped the run: repeats the step to see the problem, lets Claude correct the code, and saves the change
 * once it is proven. Publishing it is not done here, because code written by Claude runs in this task.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@SuppressWarnings("ClassFanOutComplexity") // puts all parts of a correction together
public class StepFixExecutor {

	private final StepFixProperties stepFixProperties;
	private final FixTaskFactory fixTaskFactory;
	private final FixWorkspace fixWorkspace;
	private final StepRepeater stepRepeater;
	private final FixPromptFactory fixPromptFactory;
	private final StepFixer stepFixer;
	private final StepFixStore stepFixStore;

	/**
	 * @return whether there is a proven change
	 */
	public boolean execute() {
		FixTask fixTask = fixTaskFactory.create();
		String commit = null;
		FixOutcome fixOutcome;
		try {
			String obstacle = findObstacle(fixTask);
			if (obstacle == null) {
				commit = fixWorkspace.create();
				fixOutcome = fix(fixTask, commit);
			} else {
				fixOutcome = FixOutcome.ofReason(obstacle, 0, 0);
			}
		} catch (RuntimeException e) {
			log.error("Step {} could not be corrected.", fixTask.check().stepName(), e);
			fixOutcome = FixOutcome.ofReason(e.toString(), 0, 0);
		}
		StepFixResult stepFixResult = createResult(fixTask, commit, fixOutcome);
		stepFixStore.save(stepFixResult, commit == null ? null : StringUtils.defaultIfEmpty(fixWorkspace.createPatch(), null));
		log.info(String.format("Correction of step %s: %s, %.2f USD.", stepFixResult.stepName(),
				stepFixResult.successful() ? stepFixResult.title() : stepFixResult.reason(), stepFixResult.cost()));
		return stepFixResult.successful();
	}

	private String findObstacle(FixTask fixTask) {
		if (!fixTask.stepFailed() && fixTask.findDifferences(Set.of()).isEmpty() && fixTask.findLogMessages(Set.of()).isEmpty()) {
			return "The check found nothing that a change in the code would correct";
		}
		if (stepFixStore.count(fixTask.check()) >= stepFixProperties.getMaxFixes()) {
			return "This step was already corrected as often as allowed";
		}
		return stepFixStore.getTotalCost() >= stepFixProperties.getMaxTotalCost() ? "The cost limit of all corrections is reached" : null;
	}

	private FixOutcome fix(FixTask fixTask, String commit) {
		stepRepeater.buildOriginal();
		StepRepeat original = stepRepeater.repeatOriginal(fixTask, fixTask.check().stepName());
		if (fixTask.stepFailed() && original.failure() == null) {
			return FixOutcome.ofReason("The step did not fail when it was repeated from the checkpoint before it, with the same pages, so the cause "
					+ "is probably not in the code. Resume the run", 0, 0);
		}
		if (original.failure() != null && !(fixTask.stepFailed() && original.stepFailed())) {
			return FixOutcome.ofReason("The step could not be repeated. " + original.failure(), 0, 0);
		}
		StepInvestigation stepInvestigation = fixTask.stepInvestigation().withLog(original.log());
		FixOutcome fixOutcome = stepFixer.fix(fixTask, stepInvestigation, fixPromptFactory.create(fixTask, commit, original));
		stepFixStore.addCost(fixOutcome.cost());
		return fixOutcome;
	}

	private StepFixResult createResult(FixTask fixTask, String commit, FixOutcome fixOutcome) {
		String stepName = fixTask.check().stepName();
		int stepOrder = fixTask.check().stepOrder();
		if (fixOutcome.fixSubmission() == null) {
			return new StepFixResult(StepFixResult.FORMAT_VERSION, stepName, stepOrder, false, fixOutcome.reason(), commit, null, null, List.of(),
					List.of(), null, fixOutcome.requests(), fixOutcome.cost());
		}
		FixProof fixProof = fixOutcome.fixProof();
		return new StepFixResult(StepFixResult.FORMAT_VERSION, stepName, stepOrder, true, null, commit, fixOutcome.fixSubmission().title(),
				fixOutcome.fixSubmission().description(), fixOutcome.fixSubmission().notCorrected(), fixWorkspace.getChangedFiles(),
				new StepFixResult.Proof(fixTask.stepFailed(), fixProof.firstStep(), fixProof.correctedCount(), fixProof.otherChanges(),
						fixProof.otherCorrections()),
				fixOutcome.requests(), fixOutcome.cost());
	}

}
