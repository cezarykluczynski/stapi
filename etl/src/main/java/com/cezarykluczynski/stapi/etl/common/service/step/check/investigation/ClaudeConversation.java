package com.cezarykluczynski.stapi.etl.common.service.step.check.investigation;

import com.anthropic.client.AnthropicClient;
import com.anthropic.models.beta.messages.BetaContentBlockParam;
import com.anthropic.models.beta.messages.BetaMessage;
import com.anthropic.models.beta.messages.BetaTextBlockParam;
import com.anthropic.models.beta.messages.BetaToolResultBlockParam;
import com.anthropic.models.beta.messages.BetaToolUseBlock;
import com.anthropic.models.beta.messages.BetaUsage;
import com.anthropic.models.beta.messages.MessageCreateParams;
import com.cezarykluczynski.stapi.etl.common.service.step.check.StepCheckProperties;
import lombok.extern.slf4j.Slf4j;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * One conversation with Claude. Messages are only added, never changed, because the API refuses a changed history.
 */
@Slf4j
public class ClaudeConversation {

	private static final double TOKENS_PER_PRICE = 1_000_000;

	private final AnthropicClient anthropicClient;
	private final StepCheckProperties.Claude claudeProperties;
	private final ObjectMapper objectMapper;
	private final MessageCreateParams.Builder messageCreateParamsBuilder;

	ClaudeConversation(AnthropicClient anthropicClient, StepCheckProperties.Claude claudeProperties, ObjectMapper objectMapper,
			MessageCreateParams firstRequest) {
		this.anthropicClient = anthropicClient;
		this.claudeProperties = claudeProperties;
		this.objectMapper = objectMapper;
		this.messageCreateParamsBuilder = firstRequest.toBuilder();
	}

	/**
	 * Sends the message with which the conversation was created.
	 */
	public ClaudeReply start() {
		return send();
	}

	public ClaudeReply say(String text) {
		messageCreateParamsBuilder.addUserMessage(text);
		return send();
	}

	/**
	 * @param note text for Claude after the answers, or null
	 */
	public ClaudeReply answer(List<ClaudeReply.ToolAnswer> toolAnswers, String note) {
		List<BetaContentBlockParam> blocks = new ArrayList<>();
		toolAnswers.forEach(toolAnswer -> blocks.add(BetaContentBlockParam.ofToolResult(BetaToolResultBlockParam.builder()
				.toolUseId(toolAnswer.id())
				.content(toolAnswer.text())
				.isError(toolAnswer.error())
				.build())));
		if (note != null) {
			blocks.add(BetaContentBlockParam.ofText(BetaTextBlockParam.builder().text(note).build()));
		}
		messageCreateParamsBuilder.addUserMessageOfContentBlockParams(blocks);
		return send();
	}

	private ClaudeReply send() {
		BetaMessage message = anthropicClient.beta().messages().create(messageCreateParamsBuilder.build());
		messageCreateParamsBuilder.addMessage(message);
		String stopReason = message.stopReason().map(Object::toString).orElse("none");
		double cost = cost(message.usage());
		log.info("Claude answered with stop reason {}; tokens: {} new, {} written to cache, {} from cache, {} output; {} USD.", stopReason,
				message.usage().inputTokens(), message.usage().cacheCreationInputTokens().orElse(0L),
				message.usage().cacheReadInputTokens().orElse(0L), message.usage().outputTokens(), String.format("%.3f", cost));
		List<ClaudeReply.ToolCall> toolCalls = message.content().stream()
				.flatMap(block -> block.toolUse().stream())
				.map(this::toToolCall)
				.toList();
		return new ClaudeReply(stopReason, toolCalls, cost);
	}

	private ClaudeReply.ToolCall toToolCall(BetaToolUseBlock toolUse) {
		Map<?, ?> input = Optional.<Map<?, ?>>ofNullable(toolUse._input().convert(Map.class)).orElse(Map.of());
		return new ClaudeReply.ToolCall(toolUse.id(), toolUse.name(), objectMapper.valueToTree(input));
	}

	private double cost(BetaUsage usage) {
		return (usage.inputTokens() * claudeProperties.getInputPrice()
				+ usage.outputTokens() * claudeProperties.getOutputPrice()
				+ usage.cacheCreationInputTokens().orElse(0L) * claudeProperties.getCacheWritePrice()
				+ usage.cacheReadInputTokens().orElse(0L) * claudeProperties.getCacheReadPrice()) / TOKENS_PER_PRICE;
	}

}
