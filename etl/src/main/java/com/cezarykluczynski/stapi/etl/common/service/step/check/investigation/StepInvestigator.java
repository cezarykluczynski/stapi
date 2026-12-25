package com.cezarykluczynski.stapi.etl.common.service.step.check.investigation;

import com.anthropic.errors.AnthropicException;
import com.cezarykluczynski.stapi.etl.common.service.step.check.StepCheckProperties;
import com.cezarykluczynski.stapi.etl.common.service.step.check.tool.StepCheckToolRunner;
import com.cezarykluczynski.stapi.etl.common.service.step.check.tool.WikiRequestBudget;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * Lets Claude investigate a finished step with read-only tools, until it submits a report that covers everything it was asked about.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class StepInvestigator {

	static final String SUBMIT_REPORT = "submit_report";

	private static final String TOOL_USE = "tool_use";
	private static final String END_TURN = "end_turn";
	private static final int MAX_REMINDERS = 2;
	private static final int MAX_REJECTED_REPORTS = 4;
	private static final double COST_WARNING_SHARE = 0.75;

	private final ClaudeConversationFactory claudeConversationFactory;
	private final StepPromptFactory stepPromptFactory;
	private final InvestigationReportReader investigationReportReader;
	private final StepCheckProperties stepCheckProperties;
	private final StepCheckToolRunner stepCheckToolRunner;

	public InvestigationResult investigate(StepInvestigation stepInvestigation) {
		Progress progress = new Progress();
		try {
			ClaudeConversation claudeConversation = claudeConversationFactory
					.create(stepPromptFactory.create(stepInvestigation, stepCheckProperties.getReleaseUrl()));
			return investigate(stepInvestigation, claudeConversation, progress);
		} catch (AnthropicException | IllegalStateException e) {
			log.error("Investigation of step {} failed.", stepInvestigation.stepName(), e);
			return InvestigationResult.ofFailure(e.toString(), progress.requests, progress.cost);
		}
	}

	private InvestigationResult investigate(StepInvestigation stepInvestigation, ClaudeConversation claudeConversation, Progress progress) {
		WikiRequestBudget wikiRequestBudget = new WikiRequestBudget(stepCheckProperties.getMaxWikiRequests());
		ClaudeReply claudeReply = claudeConversation.start();
		progress.add(claudeReply);
		while (progress.report == null) {
			String failure = findFailure(claudeReply, progress);
			if (failure != null) {
				return InvestigationResult.ofFailure(failure, progress.requests, progress.cost);
			}
			if (TOOL_USE.equals(claudeReply.stopReason())) {
				List<ClaudeReply.ToolAnswer> toolAnswers = new ArrayList<>();
				claudeReply.toolCalls().forEach(toolCall -> toolAnswers.add(answer(toolCall, stepInvestigation, wikiRequestBudget, progress)));
				if (progress.report != null) {
					break;
				}
				claudeReply = claudeConversation.answer(toolAnswers, createCostWarning(progress));
			} else {
				progress.reminders++;
				claudeReply = claudeConversation.say("The report is not submitted yet. Submit it with " + SUBMIT_REPORT + ".");
			}
			progress.add(claudeReply);
		}
		return InvestigationResult.ofReport(progress.report, progress.requests, progress.cost);
	}

	private String findFailure(ClaudeReply claudeReply, Progress progress) {
		StepCheckProperties.Claude claudeProperties = stepCheckProperties.getClaude();
		String failure = null;
		if (!TOOL_USE.equals(claudeReply.stopReason()) && !END_TURN.equals(claudeReply.stopReason())) {
			failure = "Claude stopped with " + claudeReply.stopReason();
		} else if (END_TURN.equals(claudeReply.stopReason()) && progress.reminders == MAX_REMINDERS) {
			failure = "Claude did not submit the report";
		} else if (progress.rejectedReports == MAX_REJECTED_REPORTS) {
			failure = "Claude did not submit a complete report";
		} else if (progress.cost > claudeProperties.getMaxCost() && !isReport(claudeReply)) {
			failure = "The cost limit of the check is reached";
		} else if (progress.requests >= claudeProperties.getMaxRequests() && !isReport(claudeReply)) {
			failure = "The request limit of the check is reached";
		}
		return failure;
	}

	private static boolean isReport(ClaudeReply claudeReply) {
		return claudeReply.toolCalls().stream().anyMatch(toolCall -> SUBMIT_REPORT.equals(toolCall.name()));
	}

	private String createCostWarning(Progress progress) {
		if (progress.warned || progress.cost < stepCheckProperties.getClaude().getMaxCost() * COST_WARNING_SHARE) {
			return null;
		}
		progress.warned = true;
		return "Most of the budget of this check is used. Finish what you are looking at, and submit the report. Mark what you could not check as "
				+ "UNEXPLAINED.";
	}

	private ClaudeReply.ToolAnswer answer(ClaudeReply.ToolCall toolCall, StepInvestigation stepInvestigation, WikiRequestBudget wikiRequestBudget,
			Progress progress) {
		log.info("Claude uses {} with {}.", toolCall.name(), StringUtils.abbreviate(String.valueOf(toolCall.input()), 300));
		if (SUBMIT_REPORT.equals(toolCall.name())) {
			return submit(toolCall, stepInvestigation, progress);
		}
		return stepCheckToolRunner.run(toolCall, stepInvestigation, wikiRequestBudget);
	}

	private ClaudeReply.ToolAnswer submit(ClaudeReply.ToolCall toolCall, StepInvestigation stepInvestigation, Progress progress) {
		try {
			progress.report = investigationReportReader.read(toolCall.input(), stepInvestigation);
			return new ClaudeReply.ToolAnswer(toolCall.id(), "accepted", false);
		} catch (IllegalArgumentException e) {
			progress.rejectedReports++;
			return new ClaudeReply.ToolAnswer(toolCall.id(), e.getMessage(), true);
		}
	}

	private static final class Progress {

		private int requests;
		private int reminders;
		private int rejectedReports;
		private double cost;
		private boolean warned;
		private InvestigationReport report;

		private void add(ClaudeReply claudeReply) {
			requests++;
			cost += claudeReply.cost();
		}

	}

}
