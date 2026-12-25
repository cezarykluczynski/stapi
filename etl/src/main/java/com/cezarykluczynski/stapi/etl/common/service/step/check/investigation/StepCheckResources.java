package com.cezarykluczynski.stapi.etl.common.service.step.check.investigation;

import lombok.Getter;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;

/**
 * Texts for Claude: the system prompt, and the names, descriptions and inputs of the tools.
 */
@Getter
@Service
public class StepCheckResources {

	private final String systemPrompt;

	private final JsonNode tools;

	public StepCheckResources(ObjectMapper objectMapper) {
		systemPrompt = read("step-check/system.md");
		tools = objectMapper.readTree(read("step-check/tools.json"));
	}

	private static String read(String path) {
		try {
			return new ClassPathResource(path).getContentAsString(StandardCharsets.UTF_8).replace("\r\n", "\n");
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

}
