package com.cezarykluczynski.stapi.etl.common.service.step.check.tool;

import com.cezarykluczynski.stapi.etl.common.service.step.check.investigation.StepInvestigation;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;

import java.util.List;

@Service
@RequiredArgsConstructor
public class SearchCodeTool implements StepCheckTool {

	private final GitRepository gitRepository;

	@Override
	public String getName() {
		return "search_code";
	}

	@Override
	public String run(JsonNode input, StepInvestigation stepInvestigation, WikiRequestBudget wikiRequestBudget) {
		List<String> lines = gitRepository.search(input.path("pattern").asString(), input.path("path").asString(""));
		return FoundLines.toText(lines);
	}

}
