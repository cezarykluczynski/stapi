package com.cezarykluczynski.stapi.etl.common.service.step.fix.claude;

import com.cezarykluczynski.stapi.etl.common.service.step.check.investigation.ClaudeInstructions;
import com.cezarykluczynski.stapi.etl.common.service.step.check.investigation.StepCheckResources;
import com.cezarykluczynski.stapi.etl.common.service.step.fix.StepFixProperties;
import lombok.Getter;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.stream.Stream;

/**
 * Texts for Claude. The tools are those of the check, except for its report, and the ones that change and prove.
 */
@Service
public class StepFixResources {

	@Getter
	private final ClaudeInstructions claudeInstructions;

	public StepFixResources(ObjectMapper objectMapper, StepCheckResources stepCheckResources, StepFixProperties stepFixProperties) {
		Stream<JsonNode> checkTools = stepCheckResources.getTools().valueStream()
				.filter(tool -> !"submit_report".equals(tool.path("name").asString()));
		List<JsonNode> tools = Stream.concat(checkTools, objectMapper.readTree(read("step-fix/tools.json")).valueStream()).toList();
		claudeInstructions = new ClaudeInstructions(read("step-fix/system.md"), tools, stepFixProperties.getEffort());
	}

	private static String read(String path) {
		try {
			return new ClassPathResource(path).getContentAsString(StandardCharsets.UTF_8).replace("\r\n", "\n");
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

}
