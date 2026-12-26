package com.cezarykluczynski.stapi.etl.common.service.step.check.investigation;

import com.anthropic.client.AnthropicClient;
import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import com.anthropic.core.JsonValue;
import com.anthropic.models.beta.AnthropicBeta;
import com.anthropic.models.beta.messages.BetaCacheControlEphemeral;
import com.anthropic.models.beta.messages.BetaOutputConfig;
import com.anthropic.models.beta.messages.BetaTool;
import com.anthropic.models.beta.messages.MessageCreateParams;
import com.cezarykluczynski.stapi.etl.common.service.step.check.StepCheckProperties;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class ClaudeConversationFactory {

	private static final String PROPERTIES = "properties";
	private static final String REQUIRED = "required";

	private final StepCheckProperties stepCheckProperties;
	private final StepCheckResources stepCheckResources;
	private final ObjectMapper objectMapper;

	/**
	 * Creates a conversation for the check of a step.
	 */
	public ClaudeConversation create(String firstMessage) {
		return create(new ClaudeInstructions(stepCheckResources.getSystemPrompt(), stepCheckResources.getTools().valueStream().toList(),
				stepCheckProperties.getClaude().getEffort()), firstMessage);
	}

	public ClaudeConversation create(ClaudeInstructions claudeInstructions, String firstMessage) {
		StepCheckProperties.Claude claudeProperties = stepCheckProperties.getClaude();
		if (StringUtils.isBlank(claudeProperties.getApiKey())) {
			throw new IllegalStateException("etl.step-check.claude.api-key is not set.");
		}
		AnthropicClient anthropicClient = AnthropicOkHttpClient.builder().apiKey(claudeProperties.getApiKey()).build();
		return new ClaudeConversation(anthropicClient, claudeProperties, objectMapper, createFirstRequest(claudeInstructions, firstMessage));
	}

	MessageCreateParams createFirstRequest(ClaudeInstructions claudeInstructions, String firstMessage) {
		StepCheckProperties.Claude claudeProperties = stepCheckProperties.getClaude();
		MessageCreateParams.Builder builder = MessageCreateParams.builder()
				.model(claudeProperties.getModel())
				.maxTokens(claudeProperties.getMaxTokens())
				.outputConfig(BetaOutputConfig.builder().effort(BetaOutputConfig.Effort.of(claudeInstructions.effort())).build())
				// caches everything sent so far, as the whole conversation is sent again with every answer
				.cacheControl(BetaCacheControlEphemeral.builder().build())
				// another model answers when the safety classifiers of this one decline a request
				.addBeta(AnthropicBeta.SERVER_SIDE_FALLBACK_2026_07_01)
				.fallbacksDefault()
				.system(claudeInstructions.systemPrompt())
				.addUserMessage(firstMessage);
		claudeInstructions.tools().forEach(tool -> builder.addTool(toBetaTool(tool)));
		return builder.build();
	}

	private BetaTool toBetaTool(JsonNode tool) {
		JsonNode inputSchema = tool.path("input_schema");
		return BetaTool.builder()
				.name(tool.path("name").asString())
				.description(tool.path("description").asString())
				.inputSchema(BetaTool.InputSchema.builder()
						.putAdditionalProperty(PROPERTIES, JsonValue.from(objectMapper.convertValue(inputSchema.path(PROPERTIES), Map.class)))
						.putAdditionalProperty(REQUIRED, JsonValue.from(objectMapper.convertValue(inputSchema.path(REQUIRED), List.class)))
						.build())
				.build();
	}

}
