package com.cezarykluczynski.stapi.etl.common.service.step.check

import com.cezarykluczynski.stapi.etl.common.checkpoint.CheckpointProperties
import com.cezarykluczynski.stapi.etl.common.service.step.check.investigation.InvestigationReport
import spock.lang.Specification

class StepCheckReportFormatterTest extends Specification {

	StepCheckReportFormatter stepCheckReportFormatter = new StepCheckReportFormatter(new CheckpointProperties(runId: '2027-01'))

	void "writes findings, first those that need a change in the code"() {
		given:
		InvestigationReport investigationReport = new InvestigationReport('56 magazines are missing.', InvestigationReport.Verdict.ATTENTION, [
				new InvestigationReport.Finding(['D2'], InvestigationReport.Cause.WIKI_EDIT, InvestigationReport.Data.RIGHT, false, 'Page was edited.', 2),
				new InvestigationReport.Finding(['D1'], InvestigationReport.Cause.CODE_PROBLEM, InvestigationReport.Data.WRONG, true, 'Lost 100%.', 5)])

		expect:
		stepCheckReportFormatter.format(result(investigationReport)) == '''\
				Check of step 28, CREATE_MAGAZINES: ATTENTION

				56 magazines are missing.

				Needs a change in the code:
				- CODE_PROBLEM, data WRONG: Lost 100%.

				Other findings:
				- WIKI_EDIT, data RIGHT: Page was edited.

				All differences: step_28_CREATE_MAGAZINES.check.json
				To accept the data as it is: run-etl.sh 2027-01 --accept CREATE_MAGAZINES'''.stripIndent()
	}

	void "leaves out titles without findings"() {
		expect:
		stepCheckReportFormatter.format(result(new InvestigationReport('Summary.', InvestigationReport.Verdict.SERIOUS, []))) == '''\
				Check of step 28, CREATE_MAGAZINES: SERIOUS

				Summary.

				All differences: step_28_CREATE_MAGAZINES.check.json
				To accept the data as it is: run-etl.sh 2027-01 --accept CREATE_MAGAZINES'''.stripIndent()
	}

	private static StepCheckResult result(InvestigationReport investigationReport) {
		new StepCheckResult(1, 'CREATE_MAGAZINES', 28, true, investigationReport, null, [], 0, [:], 1, 0.1d)
	}

}
