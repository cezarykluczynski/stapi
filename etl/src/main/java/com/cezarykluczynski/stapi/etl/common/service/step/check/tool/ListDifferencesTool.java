package com.cezarykluczynski.stapi.etl.common.service.step.check.tool;

import com.cezarykluczynski.stapi.etl.common.service.step.check.compare.Difference;
import com.cezarykluczynski.stapi.etl.common.service.step.check.compare.DifferenceGroup;
import com.cezarykluczynski.stapi.etl.common.service.step.check.investigation.StepInvestigation;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;

import java.util.List;
import java.util.stream.Collectors;

@Service
public class ListDifferencesTool implements StepCheckTool {

	private static final int PAGE_SIZE = 50;

	@Override
	public String getName() {
		return "list_differences";
	}

	@Override
	public String run(JsonNode input, StepInvestigation stepInvestigation, WikiRequestBudget wikiRequestBudget) {
		String groupId = input.path("group").asString("");
		List<Difference> differences = stepInvestigation.differenceGroups().stream()
				.filter(differenceGroup -> differenceGroup.id().equals(groupId))
				.findFirst()
				.map(DifferenceGroup::differences)
				.orElseThrow(() -> new IllegalArgumentException(String.format("There is no group %s.", groupId)));
		int offset = Math.max(0, input.path("offset").asInt(0));
		return differences.stream()
				.skip(offset)
				.limit(PAGE_SIZE)
				.map(ListDifferencesTool::describe)
				.collect(Collectors.joining("\n", String.format("%d records in %s, from %d:%n", differences.size(), groupId, offset), ""));
	}

	private static String describe(Difference difference) {
		String record = withUid(difference.name(), difference.uid());
		if (difference.field() == null) {
			return record;
		}
		return String.format("%s: %s -> %s", record, withUid(difference.oldValue(), difference.linkedUid()),
				withUid(difference.newValue(), difference.linkedUid()));
	}

	private static String withUid(String value, String uid) {
		return value == null || uid == null ? value : String.format("%s (%s)", value, uid);
	}

}
