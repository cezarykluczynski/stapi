package com.cezarykluczynski.stapi.etl.common.service.step.check.investigation

import com.cezarykluczynski.stapi.etl.common.service.step.check.compare.DifferenceGroup
import com.cezarykluczynski.stapi.etl.common.service.step.check.compare.DifferenceKind
import com.cezarykluczynski.stapi.etl.common.service.step.check.snapshot.EntityType
import spock.lang.Specification
import tools.jackson.databind.json.JsonMapper

import java.time.LocalDate

class InvestigationReportReaderTest extends Specification {

	JsonMapper jsonMapper = JsonMapper.builder().build()
	InvestigationReportValidator investigationReportValidatorMock = Mock()
	InvestigationReportReader investigationReportReader = new InvestigationReportReader(jsonMapper, investigationReportValidatorMock)

	void "returns an accepted report"() {
		given:
		StepInvestigation stepInvestigation = createStepInvestigation()

		when:
		InvestigationReport report = investigationReportReader.read(jsonMapper.readTree('{"summary": "S", "verdict": "OK"}'), stepInvestigation)

		then:
		1 * investigationReportValidatorMock.validate(_ as InvestigationReport, stepInvestigation) >> []
		0 * _
		report.summary() == 'S'
	}

	void "tells all problems"() {
		when:
		investigationReportReader.read(jsonMapper.readTree('{"summary": "S", "verdict": "OK"}'), createStepInvestigation())

		then:
		1 * investigationReportValidatorMock.validate(*_) >> ['A', 'B']
		0 * _
		IllegalArgumentException exception = thrown()
		exception.message == 'A\nB'
	}

	void "tells about an unknown value"() {
		when:
		investigationReportReader.read(jsonMapper.readTree('{"summary": "S", "verdict": "GREAT"}'), createStepInvestigation())

		then:
		0 * _
		IllegalArgumentException exception = thrown()
		exception.message.contains('GREAT')
	}

	private static StepInvestigation createStepInvestigation() {
		new StepInvestigation('CREATE_MAGAZINES', 28, 43, 'CREATE_BOOKS', 'abc', '2026-12', LocalDate.of(2026, 12, 20), 1, 1, 1, 'passed',
				[new DifferenceGroup('D1', EntityType.MAGAZINE, null, DifferenceKind.RECORD_REMOVED, null, [])], 0,
				[new StepInvestigation.LogMessage('L1', 'WARN', 3, 0, 'Oops')], [])
	}

}
