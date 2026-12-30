package com.cezarykluczynski.stapi.etl.common.service.step.check.log

import com.cezarykluczynski.stapi.etl.common.service.step.check.AcceptedChecks
import com.cezarykluczynski.stapi.etl.common.service.step.check.StepCheckResult
import com.cezarykluczynski.stapi.etl.common.service.step.check.StepCheckStore
import com.cezarykluczynski.stapi.etl.common.service.step.check.investigation.StepInvestigation
import spock.lang.Specification
import tools.jackson.databind.json.JsonMapper

class NewLogMessagesFinderTest extends Specification {

	static final String FILE_NAME = 'step_05_CREATE_STAFF.check.json'
	static final String VERSION = '2026-12'

	StepCheckStore stepCheckStoreMock
	AcceptedChecks acceptedChecksMock
	JsonMapper jsonMapper
	NewLogMessagesFinder newLogMessagesFinder

	void setup() {
		stepCheckStoreMock = Mock()
		acceptedChecksMock = Mock()
		jsonMapper = JsonMapper.builder().build()
		newLogMessagesFinder = new NewLogMessagesFinder(stepCheckStoreMock, acceptedChecksMock, jsonMapper)
	}

	void "finds messages that are new or much more frequent than in the previous run, and were not accepted"() {
		given:
		StepCheckResult previousResult = stepCheckResult(['WARN A: same': 100, 'WARN A: more': 10, 'WARN A: few': 1])
		StepCheckResult acceptedResult = stepCheckResult(['WARN A: same': 1, 'WARN A: accepted': 40])

		when:
		List<StepInvestigation.LogMessage> logMessages = newLogMessagesFinder.find(5, 'CREATE_STAFF', VERSION,
				['WARN A: same': 120, 'WARN A: more': 30, 'WARN A: few': 5, 'WARN A: new': 2, 'WARN A: accepted': 41,
				 'ERROR A: error': 1])

		then:
		1 * stepCheckStoreMock.findInPreviousRun(VERSION, FILE_NAME) >> Optional.of(jsonMapper.writeValueAsBytes(previousResult))
		1 * acceptedChecksMock.find(5, 'CREATE_STAFF') >> Optional.of(acceptedResult)
		0 * _
		logMessages == [
				new StepInvestigation.LogMessage('L1', 'ERROR', 1, 0, 'A: error'),
				new StepInvestigation.LogMessage('L2', 'WARN', 30, 10, 'A: more'),
				new StepInvestigation.LogMessage('L3', 'WARN', 2, 0, 'A: new')
		]
	}

	void "limits the number of messages"() {
		when:
		List<StepInvestigation.LogMessage> logMessages = newLogMessagesFinder.find(5, 'CREATE_STAFF', VERSION,
				(1..33).collectEntries { ['WARN A: ' + it, 100 - it] })

		then:
		1 * stepCheckStoreMock.findInPreviousRun(VERSION, FILE_NAME) >> Optional.empty()
		1 * acceptedChecksMock.find(5, 'CREATE_STAFF') >> Optional.empty()
		0 * _
		logMessages.size() == 31
		logMessages.last() == new StepInvestigation.LogMessage('L31', 'WARN', 69 + 68 + 67, 0, '3 other kinds of messages, which are in the log')
	}

	private static StepCheckResult stepCheckResult(Map<String, Integer> logPatterns) {
		new StepCheckResult(1, 'CREATE_STAFF', 5, false, null, null, [], 0, logPatterns, 0, 0)
	}

}
