package com.cezarykluczynski.stapi.etl.common.service.step.check.tool;

import com.cezarykluczynski.stapi.etl.common.service.step.check.investigation.StepInvestigation;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;

import java.time.LocalDate;

@Service
@RequiredArgsConstructor
public class ReadWikiHistoryTool implements StepCheckTool {

	private final WikiRevisionReader wikiRevisionReader;

	@Override
	public String getName() {
		return "read_wiki_history";
	}

	@Override
	public String run(JsonNode input, StepInvestigation stepInvestigation, WikiRequestBudget wikiRequestBudget) {
		// one request for the list of revisions, and one for what they changed
		wikiRequestBudget.use();
		wikiRequestBudget.use();
		return wikiRevisionReader.readHistory(input.path("title").asString(), LocalDate.parse(input.path("since").asString()),
				WikiRevisionReader.toSource(input.path("wiki").asString()));
	}

}
