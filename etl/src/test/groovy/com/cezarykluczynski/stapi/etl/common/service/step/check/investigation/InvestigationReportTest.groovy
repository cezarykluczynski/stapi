package com.cezarykluczynski.stapi.etl.common.service.step.check.investigation

import spock.lang.Specification
import tools.jackson.databind.json.JsonMapper

class InvestigationReportTest extends Specification {

	void "is read from the input of the tool"() {
		when:
		InvestigationReport report = JsonMapper.builder().build().readValue('''{"summary": "S", "verdict": "ATTENTION", "findings": [{"groups": ["D1"],
				"cause": "CODE_PROBLEM", "data": "WRONG", "code_change": true, "explanation": "E", "records_checked": 6}]}''', InvestigationReport)

		then:
		report.verdict() == InvestigationReport.Verdict.ATTENTION
		report.findings()[0].groups() == ['D1']
		report.findings()[0].cause() == InvestigationReport.Cause.CODE_PROBLEM
		report.findings()[0].data() == InvestigationReport.Data.WRONG
		report.findings()[0].needsCodeChange()
		report.findings()[0].recordsChecked() == 6
	}

	void "stops the ETL when code has to change or the verdict is serious"() {
		given:
		InvestigationReport.Finding finding = new InvestigationReport.Finding(['D1'], InvestigationReport.Cause.CODE_PROBLEM,
				InvestigationReport.Data.WRONG, codeChange, 'E', 1)

		expect:
		new InvestigationReport('S', verdict, [finding]).stopsEtl() == stops

		where:
		verdict                               | codeChange | stops
		InvestigationReport.Verdict.ATTENTION | false      | false
		InvestigationReport.Verdict.ATTENTION | true       | true
		InvestigationReport.Verdict.SERIOUS   | false      | true
	}

	void "missing lists are empty"() {
		expect:
		new InvestigationReport('S', InvestigationReport.Verdict.OK, null).findings() == []
		new InvestigationReport.Finding(null, null, null, false, null, 0).groups() == []
	}

}
