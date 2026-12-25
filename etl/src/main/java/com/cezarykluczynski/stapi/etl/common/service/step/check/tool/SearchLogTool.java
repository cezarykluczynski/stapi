package com.cezarykluczynski.stapi.etl.common.service.step.check.tool;

import com.cezarykluczynski.stapi.etl.common.service.step.check.investigation.StepInvestigation;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;

import java.util.List;
import java.util.regex.Pattern;

@Service
public class SearchLogTool implements StepCheckTool {

	@Override
	public String getName() {
		return "search_log";
	}

	@Override
	public String run(JsonNode input, StepInvestigation stepInvestigation, WikiRequestBudget wikiRequestBudget) {
		Pattern pattern = Pattern.compile(input.path("pattern").asString());
		List<String> lines = stepInvestigation.log().stream().filter(line -> pattern.matcher(line).find()).toList();
		return FoundLines.toText(lines);
	}

}
