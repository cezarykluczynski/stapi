package com.cezarykluczynski.stapi.etl.common.service.step.check.investigation;

import tools.jackson.databind.JsonNode;

import java.util.List;

/**
 * What Claude is told and can use in one kind of conversation.
 */
public record ClaudeInstructions(String systemPrompt, List<JsonNode> tools, String effort) {

	public ClaudeInstructions {
		tools = List.copyOf(tools);
	}

}
