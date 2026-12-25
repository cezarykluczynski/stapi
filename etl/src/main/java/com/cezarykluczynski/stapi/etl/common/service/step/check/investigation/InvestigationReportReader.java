package com.cezarykluczynski.stapi.etl.common.service.step.check.investigation;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.List;

@Service
@RequiredArgsConstructor
public class InvestigationReportReader {

	private final ObjectMapper objectMapper;
	private final InvestigationReportValidator investigationReportValidator;

	/**
	 * @throws IllegalArgumentException when the report cannot be accepted, with a message for Claude
	 */
	public InvestigationReport read(JsonNode input, StepInvestigation stepInvestigation) {
		InvestigationReport report;
		try {
			report = objectMapper.treeToValue(input, InvestigationReport.class);
		} catch (JacksonException e) {
			throw new IllegalArgumentException(e.getOriginalMessage(), e);
		}
		List<String> problems = investigationReportValidator.validate(report, stepInvestigation);
		if (!problems.isEmpty()) {
			throw new IllegalArgumentException(String.join("\n", problems));
		}
		return report;
	}

}
