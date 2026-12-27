package com.cezarykluczynski.stapi.etl.common.service.step.check

import com.cezarykluczynski.stapi.etl.common.service.step.check.compare.Difference
import com.cezarykluczynski.stapi.etl.common.service.step.check.compare.DifferenceKind
import com.cezarykluczynski.stapi.etl.common.service.step.check.investigation.InvestigationReport
import com.cezarykluczynski.stapi.etl.common.service.step.check.snapshot.EntityType
import spock.lang.Specification
import tools.jackson.databind.json.JsonMapper

class AcceptedChecksTest extends Specification {

	static final String STEP_NAME = 'CREATE_STAFF'
	static final String CHECK = 'step_05_CREATE_STAFF.check.json'
	static final String ACCEPTED = 'step_05_CREATE_STAFF.accepted.json'

	StepCheckProperties stepCheckProperties
	StepCheckStore stepCheckStoreMock
	JsonMapper jsonMapper
	AcceptedChecks acceptedChecks

	void setup() {
		stepCheckProperties = new StepCheckProperties(acceptedStep: STEP_NAME)
		stepCheckStoreMock = Mock()
		jsonMapper = JsonMapper.builder().build()
		acceptedChecks = new AcceptedChecks(stepCheckProperties, stepCheckStoreMock, jsonMapper)
	}

	void "keeps the check that stopped the run, when its step is set as accepted"() {
		given:
		StepCheckResult stopped = result(true, ['1'], ['WARN A': 2])

		when:
		Optional<StepCheckResult> found = acceptedChecks.find(5, STEP_NAME)

		then:
		1 * stepCheckStoreMock.find(ACCEPTED) >> Optional.empty()
		1 * stepCheckStoreMock.find(CHECK) >> json(stopped)
		1 * stepCheckStoreMock.save(ACCEPTED, jsonMapper.writeValueAsBytes(stopped))
		0 * _
		found.get() == stopped
	}

	void "adds to what was accepted before, once"() {
		given:
		StepCheckResult merged = result(true, ['1', '2'], ['WARN A': 3, 'WARN B': 1])

		when:
		Optional<StepCheckResult> found = acceptedChecks.find(5, STEP_NAME)

		then:
		1 * stepCheckStoreMock.find(ACCEPTED) >> json(result(true, ['1'], ['WARN A': 3]))
		1 * stepCheckStoreMock.find(CHECK) >> json(result(true, ['1', '2'], ['WARN A': 2, 'WARN B': 1]))
		1 * stepCheckStoreMock.save(ACCEPTED, jsonMapper.writeValueAsBytes(merged))
		0 * _
		found.get() == merged

		when:
		found = acceptedChecks.find(5, STEP_NAME)

		then:
		1 * stepCheckStoreMock.find(ACCEPTED) >> json(merged)
		1 * stepCheckStoreMock.find(CHECK) >> json(result(true, ['2'], ['WARN B': 1]))
		0 * _
		found.get().differences() == merged.differences()
	}

	void "gets what was accepted before, when the step has passed its check since, or another step is set as accepted"() {
		given:
		stepCheckProperties.acceptedStep = acceptedStep
		StepCheckResult accepted = result(true, ['1'], [:])

		when:
		Optional<StepCheckResult> found = acceptedChecks.find(5, STEP_NAME)

		then:
		1 * stepCheckStoreMock.find(ACCEPTED) >> json(accepted)
		reads * stepCheckStoreMock.find(CHECK) >> json(result(false, ['3'], [:]))
		0 * _
		found.get() == accepted

		where:
		acceptedStep    | reads
		STEP_NAME       | 1
		'CREATE_MOVIES' | 0
		null            | 0
	}

	void "accepts nothing when no check of the step has stopped the run"() {
		when:
		Optional<StepCheckResult> found = acceptedChecks.find(5, STEP_NAME)

		then:
		1 * stepCheckStoreMock.find(ACCEPTED) >> Optional.empty()
		1 * stepCheckStoreMock.find(CHECK) >> check
		0 * _
		found.empty

		where:
		check << [Optional.empty(), Optional.of(JsonMapper.builder().build().writeValueAsBytes(result(false, ['1'], [:]))),
				Optional.of(JsonMapper.builder().build().writeValueAsBytes(StepCheckResult.ofFailedStep(STEP_NAME, 5, 'Error', [:])))]
	}

	private Optional<byte[]> json(StepCheckResult stepCheckResult) {
		Optional.of(jsonMapper.writeValueAsBytes(stepCheckResult))
	}

	private static StepCheckResult result(boolean stopsEtl, List<String> uids, Map<String, Integer> logPatterns) {
		new StepCheckResult(1, STEP_NAME, 5, stopsEtl,
				stopsEtl ? new InvestigationReport('Summary.', InvestigationReport.Verdict.SERIOUS, []) : null, null,
				uids.collect { new Difference(EntityType.STAFF, it, 'Name', 'gender', DifferenceKind.VALUE_CHANGED, 'M', 'F', null) }, 0, logPatterns, 1, 0.1d)
	}

}
