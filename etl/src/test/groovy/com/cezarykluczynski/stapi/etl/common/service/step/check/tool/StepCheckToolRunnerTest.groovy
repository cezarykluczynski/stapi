package com.cezarykluczynski.stapi.etl.common.service.step.check.tool

import com.cezarykluczynski.stapi.etl.common.service.step.check.investigation.ClaudeReply
import com.cezarykluczynski.stapi.etl.common.service.step.check.investigation.StepCheckResources
import spock.lang.Specification
import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper

class StepCheckToolRunnerTest extends Specification {

	JsonNode input = JsonMapper.builder().build().createObjectNode()
	WikiRequestBudget wikiRequestBudget = new WikiRequestBudget(1)
	StepCheckTool toolMock = Mock()
	StepCheckToolRunner stepCheckToolRunner

	void setup() {
		toolMock.name >> 'get_record'
		stepCheckToolRunner = new StepCheckToolRunner([toolMock])
	}

	void "returns the answer of the tool"() {
		when:
		ClaudeReply.ToolAnswer toolAnswer = run('get_record')

		then:
		1 * toolMock.run(input, null, wikiRequestBudget) >> 'Record'
		0 * _
		toolAnswer == new ClaudeReply.ToolAnswer('t1', 'Record', false)
	}

	void "cuts long answers"() {
		when:
		ClaudeReply.ToolAnswer toolAnswer = run('get_record')

		then:
		1 * toolMock.run(*_) >> 'a' * 50000
		toolAnswer.text().startsWith('a' * 40000)
		toolAnswer.text().endsWith('[cut off after 40000 of 50000 characters]')
	}

	void "tells Claude about errors"() {
		when:
		ClaudeReply.ToolAnswer toolAnswer = run('get_record')

		then:
		1 * toolMock.run(*_) >> { throw new IllegalArgumentException('Wrong input') }
		toolAnswer.error()
		toolAnswer.text().contains('Wrong input')
	}

	void "tells Claude about unknown tools"() {
		expect:
		run('delete_record') == new ClaudeReply.ToolAnswer('t1', 'There is no such tool.', true)
	}

	void "every described tool exists"() {
		given:
		List<StepCheckTool> tools = [new ListDifferencesTool(), new GetRecordTool(null, null), new QueryDatabaseTool(null), new ReadWikiPageTool(null),
				new ReadWikiHistoryTool(null), new SearchLogTool(), new SearchCodeTool(null), new ReadCodeTool(null), new ReadCodeHistoryTool(null)]

		expect:
		tools*.name + ['submit_report'] == new StepCheckResources(JsonMapper.builder().build()).tools.valueStream()*.path('name')*.asString()
	}

	private ClaudeReply.ToolAnswer run(String name) {
		stepCheckToolRunner.run(new ClaudeReply.ToolCall('t1', name, input), null, wikiRequestBudget)
	}

}
