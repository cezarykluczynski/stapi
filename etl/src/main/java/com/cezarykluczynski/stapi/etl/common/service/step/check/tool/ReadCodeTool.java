package com.cezarykluczynski.stapi.etl.common.service.step.check.tool;

import com.cezarykluczynski.stapi.etl.common.service.step.check.investigation.StepInvestigation;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;

import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ReadCodeTool implements StepCheckTool {

	private static final int MAX_LINES = 500;

	private final GitRepository gitRepository;

	@Override
	public String getName() {
		return "read_code";
	}

	@Override
	public String run(JsonNode input, StepInvestigation stepInvestigation, WikiRequestBudget wikiRequestBudget) {
		List<String> lines = gitRepository.readFile(input.path("file").asString());
		int from = Math.max(1, input.path("from_line").asInt(1));
		int to = Math.min(lines.size(), Math.min(input.path("to_line").asInt(lines.size()), from + MAX_LINES - 1));
		List<String> numberedLines = new ArrayList<>();
		for (int number = from; number <= to; number++) {
			numberedLines.add(number + "\t" + lines.get(number - 1));
		}
		return String.format("%d lines in the file%n%s", lines.size(), String.join("\n", numberedLines));
	}

}
