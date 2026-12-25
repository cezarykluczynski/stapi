package com.cezarykluczynski.stapi.etl.common.service.step.check.tool;

import com.cezarykluczynski.stapi.etl.common.service.step.check.investigation.StepInvestigation;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.Strings;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;

@Service
@RequiredArgsConstructor
public class QueryDatabaseTool implements StepCheckTool {

	private final ReadOnlyDatabase readOnlyDatabase;

	@Override
	public String getName() {
		return "query_database";
	}

	@Override
	public String run(JsonNode input, StepInvestigation stepInvestigation, WikiRequestBudget wikiRequestBudget) {
		String sql = input.path("sql").asString("").strip().replaceFirst(";$", "");
		if (!Strings.CI.startsWithAny(sql, "select", "with")) {
			throw new IllegalArgumentException("Only SELECT is possible.");
		}
		if (sql.contains(";")) {
			throw new IllegalArgumentException("Only one statement is possible, without semicolons.");
		}
		try {
			return readOnlyDatabase.query(sql);
		} catch (DataAccessException e) {
			// the message of the exception itself does not say what is wrong with the statement
			throw new IllegalArgumentException(e.getMostSpecificCause().getMessage(), e);
		}
	}

}
