package com.cezarykluczynski.stapi.etl.common.service.step.check.tool;

import com.cezarykluczynski.stapi.etl.common.service.step.check.investigation.StepInvestigation;
import tools.jackson.databind.JsonNode;

/**
 * Something that Claude can do during the investigation of a step. Tools only read. Their descriptions are in step-check/tools.json.
 */
public interface StepCheckTool {

	String getName();

	/**
	 * @return answer for Claude; an exception becomes an error answer with its message
	 */
	String run(JsonNode input, StepInvestigation stepInvestigation, WikiRequestBudget wikiRequestBudget);

}
