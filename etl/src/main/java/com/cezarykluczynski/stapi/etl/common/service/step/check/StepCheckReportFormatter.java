package com.cezarykluczynski.stapi.etl.common.service.step.check;

import com.cezarykluczynski.stapi.etl.common.checkpoint.CheckpointProperties;
import com.cezarykluczynski.stapi.etl.common.service.step.check.investigation.InvestigationReport;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Writes the report of a check as text for people, who get it by email.
 */
@Service
@RequiredArgsConstructor
public class StepCheckReportFormatter {

	private static final String PARAGRAPH = "\n\n";
	private static final String COLON = ": ";

	private final CheckpointProperties checkpointProperties;

	public String format(StepCheckResult stepCheckResult) {
		InvestigationReport report = stepCheckResult.report();
		StringBuilder text = new StringBuilder();
		text.append("Check of step ").append(stepCheckResult.stepOrder()).append(", ").append(stepCheckResult.stepName()).append(COLON)
				.append(report.verdict()).append(PARAGRAPH).append(report.summary());
		// what stopped the run comes first
		appendFindings(text, "Needs a change in the code:", report.findings().stream().filter(InvestigationReport.Finding::needsCodeChange).toList());
		appendFindings(text, "Other findings:", report.findings().stream().filter(finding -> !finding.needsCodeChange()).toList());
		return text.append(PARAGRAPH).append("All differences: ")
				.append(StepCheckResult.createFileName(stepCheckResult.stepOrder(), stepCheckResult.stepName()))
				.append("\nTo accept the data as it is: run-etl.sh ").append(checkpointProperties.getRunId()).append(" --accept ")
				.append(stepCheckResult.stepName()).toString();
	}

	private static void appendFindings(StringBuilder text, String title, List<InvestigationReport.Finding> findings) {
		if (!findings.isEmpty()) {
			text.append(PARAGRAPH).append(title);
			findings.forEach(finding -> text.append("\n- ").append(finding.cause()).append(", data ").append(finding.data()).append(COLON)
					.append(finding.explanation()));
		}
	}

}
