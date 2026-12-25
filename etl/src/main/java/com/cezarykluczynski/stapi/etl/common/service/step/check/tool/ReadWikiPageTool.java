package com.cezarykluczynski.stapi.etl.common.service.step.check.tool;

import com.cezarykluczynski.stapi.etl.common.service.step.check.investigation.StepInvestigation;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;

@Service
@RequiredArgsConstructor
public class ReadWikiPageTool implements StepCheckTool {

	private final WikiRevisionReader wikiRevisionReader;

	@Override
	public String getName() {
		return "read_wiki_page";
	}

	@Override
	public String run(JsonNode input, StepInvestigation stepInvestigation, WikiRequestBudget wikiRequestBudget) {
		wikiRequestBudget.use();
		return wikiRevisionReader.readPage(input.path("title").asString(), input.path("revision").asLong(0),
				WikiRevisionReader.toSource(input.path("wiki").asString()));
	}

}
