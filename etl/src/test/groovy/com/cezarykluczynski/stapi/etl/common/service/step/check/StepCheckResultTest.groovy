package com.cezarykluczynski.stapi.etl.common.service.step.check

import com.cezarykluczynski.stapi.etl.common.service.step.check.compare.Difference
import com.cezarykluczynski.stapi.etl.common.service.step.check.compare.DifferenceKind
import com.cezarykluczynski.stapi.etl.common.service.step.check.investigation.InvestigationReport
import com.cezarykluczynski.stapi.etl.common.service.step.check.snapshot.EntityType
import spock.lang.Specification
import tools.jackson.databind.json.JsonMapper

class StepCheckResultTest extends Specification {

	void "is the same after it was saved as JSON"() {
		given:
		JsonMapper jsonMapper = JsonMapper.builder().build()
		Difference difference = new Difference(EntityType.STAFF, 'STMA0000000001', 'Name', 'gender', DifferenceKind.VALUE_CHANGED, 'M', 'F', null)
		InvestigationReport investigationReport = new InvestigationReport('Summary', InvestigationReport.Verdict.ATTENTION, [
				new InvestigationReport.Finding(['D1'], InvestigationReport.Cause.CODE_PROBLEM, InvestigationReport.Data.WRONG, true, 'Why', 3)])
		StepCheckResult stepCheckResult = new StepCheckResult(StepCheckResult.FORMAT_VERSION, 'CREATE_STAFF', 5, true, investigationReport, null,
				[difference], 7, ['WARN A: #': 2], 4, 0.36d)

		expect:
		jsonMapper.readValue(jsonMapper.writeValueAsBytes(stepCheckResult), StepCheckResult) == stepCheckResult
	}

	void "tolerates missing lists, and creates file name"() {
		when:
		StepCheckResult stepCheckResult = new StepCheckResult(1, 'CREATE_STAFF', 5, false, null, 'failure', null, 0, null, 0, 0)

		then:
		stepCheckResult.differences() == []
		stepCheckResult.logPatterns() == [:]
		StepCheckResult.createFileName(5, 'CREATE_STAFF') == 'step_05_CREATE_STAFF.check.json'
	}

	void "tells a step that failed from one that its check stopped"() {
		given:
		StepCheckResult failed = StepCheckResult.ofFailedStep('CREATE_STAFF', 5, 'Error', ['WARN A': 1])

		expect:
		failed == new StepCheckResult(1, 'CREATE_STAFF', 5, true, null, 'Error', [], 0, ['WARN A': 1], 0, 0)
		failed.stepFailed()
		!new StepCheckResult(1, 'CREATE_STAFF', 5, false, null, 'failure', null, 0, null, 0, 0).stepFailed()
	}

}
