package com.cezarykluczynski.stapi.etl.common.service.step.check.investigation

import com.cezarykluczynski.stapi.etl.common.service.step.check.compare.DifferenceGroup
import com.cezarykluczynski.stapi.etl.common.service.step.check.compare.DifferenceKind
import com.cezarykluczynski.stapi.etl.common.service.step.check.snapshot.EntityType
import spock.lang.Specification

import java.time.LocalDate

class InvestigationReportValidatorTest extends Specification {

	InvestigationReportValidator investigationReportValidator = new InvestigationReportValidator()

	void "accepts a report that covers everything"() {
		expect:
		validate(InvestigationReport.Verdict.OK, finding(['D1', 'L1'])) == []
	}

	void "names groups that are missing or unknown"() {
		expect:
		validate(InvestigationReport.Verdict.OK, finding(['D1', 'D7'])) == ['No finding explains L1.', 'There is no group D7.']
	}

	void "requires all fields"() {
		expect:
		investigationReportValidator.validate(new InvestigationReport(' ', null, [new InvestigationReport.Finding(['D1', 'L1'], null, null, false,
				'', 0)]), stepInvestigation()) == ['The report needs a summary and a verdict.',
				'The finding for D1, L1 needs a cause, data and an explanation.']
	}

	void "does not accept a code change for right data"() {
		expect:
		validate(InvestigationReport.Verdict.ATTENTION, finding(['D1', 'L1'], InvestigationReport.Data.RIGHT, true)) ==
				['The finding for D1, L1 says that the data is right, but also that a change in the code would correct it.']
	}

	void "does not accept verdict OK for wrong or unexplained data"() {
		expect:
		validate(InvestigationReport.Verdict.OK, finding).size() == 1
		validate(InvestigationReport.Verdict.ATTENTION, finding) == []

		where:
		finding << [
				finding(['D1', 'L1'], InvestigationReport.Data.WRONG),
				finding(['D1', 'L1'], InvestigationReport.Data.UNKNOWN),
				finding(['D1', 'L1'], InvestigationReport.Data.RIGHT, false, InvestigationReport.Cause.UNEXPLAINED)
		]
	}

	private List<String> validate(InvestigationReport.Verdict verdict, InvestigationReport.Finding finding) {
		investigationReportValidator.validate(new InvestigationReport('S', verdict, [finding]), stepInvestigation())
	}

	private static InvestigationReport.Finding finding(List<String> groups, InvestigationReport.Data data = InvestigationReport.Data.RIGHT,
			boolean codeChange = false, InvestigationReport.Cause cause = InvestigationReport.Cause.WIKI_EDIT) {
		new InvestigationReport.Finding(groups, cause, data, codeChange, 'E', 1)
	}

	private static StepInvestigation stepInvestigation() {
		new StepInvestigation('CREATE_MAGAZINES', 28, 43, 'CREATE_BOOKS', 'abc', '2026-12', LocalDate.of(2026, 12, 20), 1, 1, 1, 'passed',
				[new DifferenceGroup('D1', EntityType.MAGAZINE, null, DifferenceKind.RECORD_REMOVED, null, [])], 0,
				[new StepInvestigation.LogMessage('L1', 'WARN', 3, 0, 'Oops')], [])
	}

}
