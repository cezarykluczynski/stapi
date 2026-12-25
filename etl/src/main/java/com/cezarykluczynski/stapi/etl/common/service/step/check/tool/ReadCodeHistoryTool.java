package com.cezarykluczynski.stapi.etl.common.service.step.check.tool;

import com.cezarykluczynski.stapi.etl.common.service.step.check.investigation.StepInvestigation;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;

import java.time.LocalDate;

@Service
@RequiredArgsConstructor
public class ReadCodeHistoryTool implements StepCheckTool {

	private final GitRepository gitRepository;

	@Override
	public String getName() {
		return "read_code_history";
	}

	@Override
	public String run(JsonNode input, StepInvestigation stepInvestigation, WikiRequestBudget wikiRequestBudget) {
		String history = String.join("\n", gitRepository.readHistory(input.path("path").asString(""),
				LocalDate.parse(input.path("since").asString())));
		return history.isEmpty() ? "no commits" : history;
	}

}
