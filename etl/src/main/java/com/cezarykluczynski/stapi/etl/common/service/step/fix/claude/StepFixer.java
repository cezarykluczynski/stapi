package com.cezarykluczynski.stapi.etl.common.service.step.fix.claude;

import com.cezarykluczynski.stapi.etl.common.service.step.check.StepCheckProperties;
import com.cezarykluczynski.stapi.etl.common.service.step.check.investigation.ClaudeConversation;
import com.cezarykluczynski.stapi.etl.common.service.step.check.investigation.ClaudeConversationFactory;
import com.cezarykluczynski.stapi.etl.common.service.step.check.investigation.ClaudeReply;
import com.cezarykluczynski.stapi.etl.common.service.step.check.investigation.StepInvestigation;
import com.cezarykluczynski.stapi.etl.common.service.step.check.tool.WikiRequestBudget;
import com.cezarykluczynski.stapi.etl.common.service.step.fix.FixTask;
import com.cezarykluczynski.stapi.etl.common.service.step.fix.StepFixProperties;
import com.cezarykluczynski.stapi.etl.common.service.step.fix.proof.FixProof;
import com.cezarykluczynski.stapi.etl.common.service.step.fix.proof.FixProver;
import com.cezarykluczynski.stapi.etl.configuration.job.properties.StepToStepPropertiesProvider;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Lets Claude change the code until a change is proven, or until it says that none is right.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@SuppressWarnings("ClassFanOutComplexity") // the place where the conversation, the tools and the proof meet
public class StepFixer {

	static final String SUBMIT_FIX = "submit_fix";
	static final String REPORT_NO_FIX = "report_no_fix";

	private static final String TOOL_USE = "tool_use";
	private static final String END_TURN = "end_turn";
	private static final int MAX_REMINDERS = 2;
	private static final int MAX_LOGGED_INPUT_LENGTH = 300;
	private static final int MAX_REASON_LENGTH = 2000;
	private static final double COST_WARNING_SHARE = 0.75;

	private final ClaudeConversationFactory claudeConversationFactory;
	private final StepFixResources stepFixResources;
	private final FixToolRunner fixToolRunner;
	private final FixProver fixProver;
	private final StepFixProperties stepFixProperties;
	private final StepCheckProperties stepCheckProperties;
	private final StepToStepPropertiesProvider stepToStepPropertiesProvider;
	private final ObjectMapper objectMapper;

	/**
	 * @param stepInvestigation what the tools of the check show
	 */
	public FixOutcome fix(FixTask fixTask, StepInvestigation stepInvestigation, String firstMessage) {
		Progress progress = new Progress();
		try {
			ClaudeConversation claudeConversation = claudeConversationFactory.create(stepFixResources.getClaudeInstructions(), firstMessage);
			return fix(fixTask, stepInvestigation, claudeConversation, progress);
		} catch (RuntimeException e) {
			log.error("Correction of step {} failed.", fixTask.check().stepName(), e);
			return FixOutcome.ofReason(e.toString(), progress.requests, progress.cost);
		}
	}

	private FixOutcome fix(FixTask fixTask, StepInvestigation stepInvestigation, ClaudeConversation claudeConversation, Progress progress) {
		WikiRequestBudget wikiRequestBudget = new WikiRequestBudget(stepCheckProperties.getMaxWikiRequests());
		ClaudeReply claudeReply = claudeConversation.start();
		progress.add(claudeReply);
		while (true) {
			String failure = findFailure(claudeReply, progress);
			if (failure != null) {
				return FixOutcome.ofReason(failure, progress.requests, progress.cost);
			}
			if (TOOL_USE.equals(claudeReply.stopReason())) {
				List<ClaudeReply.ToolAnswer> toolAnswers = new ArrayList<>();
				for (ClaudeReply.ToolCall toolCall : claudeReply.toolCalls()) {
					log.info("Claude uses {} with {}.", toolCall.name(),
							StringUtils.abbreviate(String.valueOf(toolCall.input()), MAX_LOGGED_INPUT_LENGTH));
					toolAnswers.add(switch (toolCall.name()) {
						case SUBMIT_FIX -> submit(toolCall, fixTask, progress);
						case REPORT_NO_FIX -> reportNoFix(toolCall, progress);
						default -> fixToolRunner.run(toolCall, stepInvestigation, wikiRequestBudget);
					});
					if (progress.outcome != null) {
						return progress.outcome;
					}
				}
				claudeReply = claudeConversation.answer(toolAnswers, createCostWarning(progress));
			} else {
				progress.reminders++;
				claudeReply = claudeConversation.say(String.format("Nothing is submitted yet. Use %s or %s.", SUBMIT_FIX, REPORT_NO_FIX));
			}
			progress.add(claudeReply);
		}
	}

	private ClaudeReply.ToolAnswer submit(ClaudeReply.ToolCall toolCall, FixTask fixTask, Progress progress) {
		FixSubmission fixSubmission;
		String firstStep;
		try {
			fixSubmission = objectMapper.treeToValue(toolCall.input(), FixSubmission.class);
			firstStep = StringUtils.defaultIfBlank(fixSubmission.firstStep(), fixTask.check().stepName());
			validate(fixSubmission, firstStep, fixTask);
		} catch (JacksonException | IllegalArgumentException e) {
			return new ClaudeReply.ToolAnswer(toolCall.id(), e.getMessage(), true);
		}
		Set<String> notCorrected = fixSubmission.notCorrected().stream().map(FixSubmission.NotCorrected::group).collect(Collectors.toSet());
		FixProof fixProof = fixProver.prove(fixTask, firstStep, notCorrected, fixSubmission.lossesExplained());
		log.info("Proof from step {}, problems: {}", firstStep, fixProof.problems());
		if (fixProof.successful()) {
			progress.outcome = new FixOutcome(fixSubmission, fixProof, null, progress.requests, progress.cost);
		} else {
			progress.failedProofs++;
			if (progress.failedProofs == stepFixProperties.getMaxProofs()) {
				progress.outcome = FixOutcome.ofReason("No change of Claude was proven. Last result: "
						+ StringUtils.abbreviate(String.join(" ", fixProof.problems()), MAX_REASON_LENGTH), progress.requests, progress.cost);
			}
		}
		return new ClaudeReply.ToolAnswer(toolCall.id(), String.format("Not proven. %s%nYou can submit %d more times.",
				String.join("\n\n", fixProof.problems()), stepFixProperties.getMaxProofs() - progress.failedProofs), true);
	}

	private void validate(FixSubmission fixSubmission, String firstStep, FixTask fixTask) {
		if (StringUtils.isAnyBlank(fixSubmission.title(), fixSubmission.description())) {
			throw new IllegalArgumentException("The change needs a title and a description.");
		}
		if (fixSubmission.notCorrected().stream().anyMatch(notCorrected -> StringUtils.isAnyBlank(notCorrected.group(), notCorrected.reason()))) {
			throw new IllegalArgumentException("Each finding that is not corrected needs a reason.");
		}
		if (!stepToStepPropertiesProvider.provide().containsKey(firstStep)
				|| stepToStepPropertiesProvider.provide().get(firstStep).getOrder() > fixTask.check().stepOrder()) {
			throw new IllegalArgumentException(String.format("%s is not a step that runs before %s.", firstStep, fixTask.check().stepName()));
		}
	}

	private static ClaudeReply.ToolAnswer reportNoFix(ClaudeReply.ToolCall toolCall, Progress progress) {
		String reason = toolCall.input().path("reason").asString("");
		if (!reason.isBlank()) {
			progress.outcome = FixOutcome.ofReason(reason, progress.requests, progress.cost);
		}
		return new ClaudeReply.ToolAnswer(toolCall.id(), "Give a reason.", true);
	}

	private String findFailure(ClaudeReply claudeReply, Progress progress) {
		boolean toolUse = TOOL_USE.equals(claudeReply.stopReason());
		boolean submits = claudeReply.toolCalls().stream().anyMatch(toolCall -> Set.of(SUBMIT_FIX, REPORT_NO_FIX).contains(toolCall.name()));
		String failure = null;
		if (!toolUse && !END_TURN.equals(claudeReply.stopReason())) {
			failure = "Claude stopped with " + claudeReply.stopReason();
		} else if (!toolUse && progress.reminders == MAX_REMINDERS) {
			failure = "Claude did not submit anything";
		} else if (progress.cost > stepFixProperties.getMaxCost() && !submits) {
			failure = "The cost limit of the correction is reached";
		} else if (progress.requests >= stepFixProperties.getMaxRequests() && !submits) {
			failure = "The request limit of the correction is reached";
		}
		return failure;
	}

	private String createCostWarning(Progress progress) {
		if (progress.costWarning || progress.cost < stepFixProperties.getMaxCost() * COST_WARNING_SHARE) {
			return null;
		}
		progress.costWarning = true;
		return "Most of the budget for this correction is used. Submit what you have, or report why no change is right.";
	}

	private static final class Progress {

		private int requests;
		private double cost;
		private int reminders;
		private int failedProofs;
		private boolean costWarning;
		private FixOutcome outcome;

		private void add(ClaudeReply claudeReply) {
			requests++;
			cost += claudeReply.cost();
		}

	}

}
