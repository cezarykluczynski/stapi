package com.cezarykluczynski.stapi.etl.common.service.step.check.tool;

import com.cezarykluczynski.stapi.etl.common.service.step.check.investigation.ClaudeReply;
import com.cezarykluczynski.stapi.etl.common.service.step.check.investigation.StepInvestigation;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Runs the tools that Claude calls. What goes wrong in them is told to Claude, who can correct the input.
 */
@Slf4j
@Service
public class StepCheckToolRunner {

	private static final int MAX_LENGTH = 40_000;

	private final Map<String, StepCheckTool> tools;

	public StepCheckToolRunner(List<StepCheckTool> tools) {
		this.tools = tools.stream().collect(Collectors.toMap(StepCheckTool::getName, Function.identity()));
	}

	public ClaudeReply.ToolAnswer run(ClaudeReply.ToolCall toolCall, StepInvestigation stepInvestigation, WikiRequestBudget wikiRequestBudget) {
		StepCheckTool tool = tools.get(toolCall.name());
		if (tool == null) {
			return new ClaudeReply.ToolAnswer(toolCall.id(), "There is no such tool.", true);
		}
		try {
			return new ClaudeReply.ToolAnswer(toolCall.id(), limit(tool.run(toolCall.input(), stepInvestigation, wikiRequestBudget)), false);
		} catch (RuntimeException e) {
			log.info("Tool {} failed.", toolCall.name(), e);
			return new ClaudeReply.ToolAnswer(toolCall.id(), limit(e.toString()), true);
		}
	}

	private static String limit(String text) {
		return text.length() <= MAX_LENGTH ? text
				: String.format("%s%n[cut off after %d of %d characters]", text.substring(0, MAX_LENGTH), MAX_LENGTH, text.length());
	}

}
