package com.cezarykluczynski.stapi.etl.common.service.step.check.investigation

import com.cezarykluczynski.stapi.etl.common.service.step.check.StepCheckProperties
import com.cezarykluczynski.stapi.etl.common.service.step.check.compare.DifferenceGroup
import com.cezarykluczynski.stapi.etl.common.service.step.check.compare.DifferenceKind
import com.cezarykluczynski.stapi.etl.common.service.step.check.snapshot.EntityType
import com.cezarykluczynski.stapi.etl.common.service.step.check.tool.StepCheckToolRunner
import com.cezarykluczynski.stapi.etl.common.service.step.check.tool.WikiRequestBudget
import spock.lang.Specification
import tools.jackson.databind.json.JsonMapper

import java.time.LocalDate

class StepInvestigatorTest extends Specification {

	static final InvestigationReport REPORT = new InvestigationReport('S', InvestigationReport.Verdict.OK, [])

	ClaudeConversationFactory claudeConversationFactoryMock = Mock()
	StepPromptFactory stepPromptFactoryMock = Mock()
	InvestigationReportReader investigationReportReaderMock = Mock()
	StepCheckProperties stepCheckProperties = new StepCheckProperties()
	StepCheckToolRunner stepCheckToolRunnerMock = Mock()
	ClaudeConversation claudeConversationMock = Mock()
	StepInvestigation stepInvestigation = createStepInvestigation()
	StepInvestigator stepInvestigator = new StepInvestigator(claudeConversationFactoryMock, stepPromptFactoryMock, investigationReportReaderMock,
			stepCheckProperties, stepCheckToolRunnerMock)

	void "answers tools until the report is accepted"() {
		given:
		ClaudeReply.ToolCall first = toolCall('list_differences')
		ClaudeReply.ToolCall second = toolCall('get_record')
		ClaudeReply.ToolCall report = toolCall('submit_report')
		ClaudeReply.ToolAnswer answer = new ClaudeReply.ToolAnswer('t', 'A', false)

		when:
		InvestigationResult investigationResult = stepInvestigator.investigate(stepInvestigation)

		then:
		1 * stepPromptFactoryMock.create(stepInvestigation, 'https://stapi.co') >> 'Prompt'
		1 * claudeConversationFactoryMock.create('Prompt') >> claudeConversationMock
		1 * claudeConversationMock.start() >> new ClaudeReply('tool_use', [first, second], 0.5)
		1 * stepCheckToolRunnerMock.run(first, stepInvestigation, _ as WikiRequestBudget) >> answer
		1 * stepCheckToolRunnerMock.run(second, stepInvestigation, _ as WikiRequestBudget) >> answer
		1 * claudeConversationMock.answer([answer, answer], null) >> new ClaudeReply('tool_use', [report], 0.5)
		1 * investigationReportReaderMock.read(report.input(), stepInvestigation) >> { throw new IllegalArgumentException('Incomplete') }
		1 * claudeConversationMock.answer([new ClaudeReply.ToolAnswer('t', 'Incomplete', true)], null) >> new ClaudeReply('tool_use', [report], 0.5)
		1 * investigationReportReaderMock.read(report.input(), stepInvestigation) >> REPORT
		0 * _
		investigationResult == new InvestigationResult(REPORT, null, 3, 1.5)
	}

	void "reminds of the report, then gives up"() {
		when:
		InvestigationResult investigationResult = stepInvestigator.investigate(stepInvestigation)

		then:
		1 * stepPromptFactoryMock.create(*_) >> 'Prompt'
		1 * claudeConversationFactoryMock.create('Prompt') >> claudeConversationMock
		1 * claudeConversationMock.start() >> new ClaudeReply('end_turn', [], 0)
		2 * claudeConversationMock.say(_ as String) >> new ClaudeReply('end_turn', [], 0)
		0 * _
		investigationResult == new InvestigationResult(null, 'Claude did not submit the report', 3, 0)
	}

	void "does not run tools of a response that was cut off or refused"() {
		when:
		InvestigationResult investigationResult = stepInvestigator.investigate(stepInvestigation)

		then:
		1 * stepPromptFactoryMock.create(*_) >> 'Prompt'
		1 * claudeConversationFactoryMock.create('Prompt') >> claudeConversationMock
		1 * claudeConversationMock.start() >> new ClaudeReply(stopReason, [toolCall('submit_report')], 0.1)
		0 * _
		investigationResult == new InvestigationResult(null, 'Claude stopped with ' + stopReason, 1, 0.1)

		where:
		stopReason << ['refusal', 'max_tokens', 'schema_enforcement_failed']
	}

	void "warns before the cost limit, once, and stops at the limit"() {
		given:
		ClaudeReply claudeReply = new ClaudeReply('tool_use', [toolCall('get_record')], 0.8)

		when:
		InvestigationResult investigationResult = stepInvestigator.investigate(stepInvestigation)

		then:
		1 * stepPromptFactoryMock.create(*_) >> 'Prompt'
		1 * claudeConversationFactoryMock.create('Prompt') >> claudeConversationMock
		1 * claudeConversationMock.start() >> new ClaudeReply('tool_use', [toolCall('get_record')], 2.3)
		1 * claudeConversationMock.answer(_ as List, _ as String) >> new ClaudeReply('tool_use',
				[toolCall('get_record')], 0.1)
		1 * claudeConversationMock.answer(_ as List, null) >> claudeReply
		2 * stepCheckToolRunnerMock.run(*_) >> new ClaudeReply.ToolAnswer('t', 'A', false)
		0 * _
		investigationResult.report() == null
		investigationResult.failure() == 'The cost limit of the check is reached'
		investigationResult.requests() == 3
	}

	void "accepts a report that crossed the cost limit"() {
		when:
		InvestigationResult investigationResult = stepInvestigator.investigate(stepInvestigation)

		then:
		1 * stepPromptFactoryMock.create(*_) >> 'Prompt'
		1 * claudeConversationFactoryMock.create('Prompt') >> claudeConversationMock
		1 * claudeConversationMock.start() >> new ClaudeReply('tool_use', [toolCall('submit_report')], 5)
		1 * investigationReportReaderMock.read(*_) >> REPORT
		0 * _
		investigationResult.report() == REPORT
	}

	void "stops at the request limit"() {
		given:
		stepCheckProperties.claude.maxRequests = 1

		when:
		InvestigationResult investigationResult = stepInvestigator.investigate(stepInvestigation)

		then:
		1 * stepPromptFactoryMock.create(*_) >> 'Prompt'
		1 * claudeConversationFactoryMock.create('Prompt') >> claudeConversationMock
		1 * claudeConversationMock.start() >> new ClaudeReply('tool_use', [toolCall('get_record')], 0)
		0 * _
		investigationResult.failure() == 'The request limit of the check is reached'
	}

	void "gives up after four incomplete reports"() {
		when:
		InvestigationResult investigationResult = stepInvestigator.investigate(stepInvestigation)

		then:
		1 * stepPromptFactoryMock.create(*_) >> 'Prompt'
		1 * claudeConversationFactoryMock.create('Prompt') >> claudeConversationMock
		1 * claudeConversationMock.start() >> new ClaudeReply('tool_use', [toolCall('submit_report')], 0)
		4 * investigationReportReaderMock.read(*_) >> { throw new IllegalArgumentException('Incomplete') }
		4 * claudeConversationMock.answer(*_) >> new ClaudeReply('tool_use', [toolCall('submit_report')], 0)
		0 * _
		investigationResult.failure() == 'Claude did not submit a complete report'
	}

	void "an unavailable API is a failure of the check, not of the ETL"() {
		when:
		InvestigationResult investigationResult = stepInvestigator.investigate(stepInvestigation)

		then:
		1 * stepPromptFactoryMock.create(*_) >> 'Prompt'
		1 * claudeConversationFactoryMock.create('Prompt') >> { throw new IllegalStateException('No key') }
		0 * _
		investigationResult.report() == null
		investigationResult.failure().contains('No key')
	}

	private static ClaudeReply.ToolCall toolCall(String name) {
		new ClaudeReply.ToolCall('t', name, JsonMapper.builder().build().createObjectNode())
	}

	private static StepInvestigation createStepInvestigation() {
		new StepInvestigation('CREATE_MAGAZINES', 28, 43, 'CREATE_BOOKS', 'abc', '2026-12', LocalDate.of(2026, 12, 20), 1, 1, 1, 'passed',
				[new DifferenceGroup('D1', EntityType.MAGAZINE, null, DifferenceKind.RECORD_REMOVED, null, [])], 0,
				[new StepInvestigation.LogMessage('L1', 'WARN', 3, 0, 'Oops')], [])
	}

}
