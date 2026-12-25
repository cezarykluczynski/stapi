package com.cezarykluczynski.stapi.etl.common.service.step.check.tool;

import com.cezarykluczynski.stapi.etl.common.service.step.check.StepCheckProperties;
import com.cezarykluczynski.stapi.etl.common.service.step.check.investigation.StepInvestigation;
import com.cezarykluczynski.stapi.etl.common.service.step.check.snapshot.ApiSnapshotReader;
import com.cezarykluczynski.stapi.etl.common.service.step.check.snapshot.EntityType;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;

@Service
@RequiredArgsConstructor
public class GetRecordTool implements StepCheckTool {

	private final ApiSnapshotReader apiSnapshotReader;
	private final StepCheckProperties stepCheckProperties;

	@Override
	public String getName() {
		return "get_record";
	}

	@Override
	public String run(JsonNode input, StepInvestigation stepInvestigation, WikiRequestBudget wikiRequestBudget) {
		EntityType entityType = EntityType.valueOf(input.path("entity_type").asString());
		boolean release = "release".equals(input.path("side").asString());
		String url = release ? stepCheckProperties.getReleaseUrl() : stepCheckProperties.getCurrentUrl();
		return apiSnapshotReader.readRecord(url, entityType, input.path("uid").asString())
				.map(JsonNode::toString)
				.orElse("not found");
	}

}
