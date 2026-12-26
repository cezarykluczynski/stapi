package com.cezarykluczynski.stapi.etl.common.service.step.check.difference

import com.cezarykluczynski.stapi.etl.common.service.step.check.AcceptedChecks
import com.cezarykluczynski.stapi.etl.common.service.step.check.StepCheckResult
import com.cezarykluczynski.stapi.etl.common.service.step.check.StepCheckStore
import com.cezarykluczynski.stapi.etl.common.service.step.check.compare.Difference
import com.cezarykluczynski.stapi.etl.common.service.step.check.compare.DifferenceKind
import com.cezarykluczynski.stapi.etl.common.service.step.check.investigation.InvestigationReport
import com.cezarykluczynski.stapi.etl.common.service.step.check.snapshot.EntityType
import com.cezarykluczynski.stapi.etl.configuration.job.properties.StepProperties
import com.cezarykluczynski.stapi.etl.configuration.job.properties.StepToStepPropertiesProvider
import spock.lang.Specification
import tools.jackson.databind.json.JsonMapper

class ReportedDifferencesTest extends Specification {

	StepCheckStore stepCheckStoreMock
	AcceptedChecks acceptedChecksMock
	StepToStepPropertiesProvider stepToStepPropertiesProviderMock
	JsonMapper jsonMapper
	ReportedDifferences reportedDifferences

	void setup() {
		stepCheckStoreMock = Mock()
		acceptedChecksMock = Mock()
		stepToStepPropertiesProviderMock = Mock()
		jsonMapper = JsonMapper.builder().build()
		reportedDifferences = new ReportedDifferences(stepCheckStoreMock, acceptedChecksMock, stepToStepPropertiesProviderMock, jsonMapper)
	}

	void "loads differences of earlier steps once, without those that were not explained, or that stopped the run and were not accepted"() {
		when:
		List<Boolean> found = ['1', '2', '3', '5', '6'].collect { reportedDifferences.contains(difference(it), 5) }

		then:
		1 * stepToStepPropertiesProviderMock.provide() >> [STEP_1: step(1), STEP_2: step(2), STEP_3: step(3), STEP_4: step(4), STEP_5: step(5),
				STEP_6: step(6)]
		4 * acceptedChecksMock.find({ it < 5 }, _ as String) >> Optional.empty()
		1 * acceptedChecksMock.find(5, 'STEP_5') >> Optional.of(stepCheckResult('5', true, null))
		1 * stepCheckStoreMock.find('step_01_STEP_1.check.json') >> result('1', false, null)
		1 * stepCheckStoreMock.find('step_02_STEP_2.check.json') >> result('2', true, null)
		1 * stepCheckStoreMock.find('step_03_STEP_3.check.json') >> result('3', false, 'No answer')
		1 * stepCheckStoreMock.find('step_04_STEP_4.check.json') >> Optional.empty()
		0 * _
		found == [true, false, false, true, false]
	}

	void "remembers added differences"() {
		given:
		stepToStepPropertiesProviderMock.provide() >> [:]

		expect:
		!reportedDifferences.contains(difference('1'), 5)

		when:
		reportedDifferences.add([difference('1')])

		then:
		reportedDifferences.contains(difference('1'), 6)
	}

	private Optional<byte[]> result(String uid, boolean stopsEtl, String failure) {
		Optional.of(jsonMapper.writeValueAsBytes(stepCheckResult(uid, stopsEtl, failure)))
	}

	private static StepCheckResult stepCheckResult(String uid, boolean stopsEtl, String failure) {
		InvestigationReport investigationReport = failure == null
				? new InvestigationReport('Summary', InvestigationReport.Verdict.OK, []) : null
		new StepCheckResult(1, 'STEP', 1, stopsEtl, investigationReport, failure, [difference(uid)], 0, [:], 1, 0.1d)
	}

	private static Difference difference(String uid) {
		new Difference(EntityType.STAFF, uid, 'Name', 'gender', DifferenceKind.VALUE_CHANGED, 'M', 'F', null)
	}

	private static StepProperties step(int order) {
		new StepProperties(order: order)
	}

}
