package com.cezarykluczynski.stapi.etl.common.service.step.check.investigation;

import tools.jackson.databind.JsonNode;

import java.util.List;

/**
 * @param stopReason as in the Messages API, for example tool_use or end_turn
 * @param cost USD for this request
 */
public record ClaudeReply(String stopReason, List<ToolCall> toolCalls, double cost) {

	public ClaudeReply {
		toolCalls = List.copyOf(toolCalls);
	}

	public record ToolCall(String id, String name, JsonNode input) {
	}

	public record ToolAnswer(String id, String text, boolean error) {
	}

}
