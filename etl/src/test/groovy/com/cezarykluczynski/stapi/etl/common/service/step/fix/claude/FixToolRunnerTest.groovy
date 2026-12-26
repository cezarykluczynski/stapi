package com.cezarykluczynski.stapi.etl.common.service.step.fix.claude

import com.cezarykluczynski.stapi.etl.common.service.step.check.investigation.ClaudeReply
import com.cezarykluczynski.stapi.etl.common.service.step.check.investigation.StepInvestigation
import com.cezarykluczynski.stapi.etl.common.service.step.check.tool.StepCheckToolRunner
import com.cezarykluczynski.stapi.etl.common.service.step.check.tool.WikiRequestBudget
import com.cezarykluczynski.stapi.etl.common.service.step.fix.AbstractFixTaskTest
import com.cezarykluczynski.stapi.etl.common.service.step.fix.sandbox.BuildResult
import com.cezarykluczynski.stapi.etl.common.service.step.fix.sandbox.SandboxBuild
import com.cezarykluczynski.stapi.etl.common.service.step.fix.workspace.FixWorkspace
import tools.jackson.databind.json.JsonMapper

class FixToolRunnerTest extends AbstractFixTaskTest {

	static final StepInvestigation INVESTIGATION = createFixTask().stepInvestigation()

	WikiRequestBudget wikiRequestBudget = new WikiRequestBudget(1)
	StepCheckToolRunner stepCheckToolRunnerMock = Mock()
	FixWorkspace fixWorkspaceMock = Mock()
	SandboxBuild sandboxBuildMock = Mock()
	FixToolRunner fixToolRunner = new FixToolRunner(stepCheckToolRunnerMock, fixWorkspaceMock, sandboxBuildMock)

	void "changes files"() {
		when:
		ClaudeReply.ToolAnswer edited = run('edit_file', [file: 'A.java', old_text: 'a', new_text: ''])
		ClaudeReply.ToolAnswer created = run('create_file', [file: 'B.java', content: 'b'])

		then:
		1 * fixWorkspaceMock.edit('A.java', 'a', '')
		1 * fixWorkspaceMock.write('B.java', 'b')
		0 * _
		edited == new ClaudeReply.ToolAnswer('t', 'Changed.', false)
		created == new ClaudeReply.ToolAnswer('t', 'Saved.', false)
	}

	void "runs tests and static checks"() {
		when:
		ClaudeReply.ToolAnswer tests = run('run_tests', [module: 'etl', tests: ['*ATest']])
		ClaudeReply.ToolAnswer staticChecks = run('run_static_checks', [module: 'util'])

		then:
		1 * sandboxBuildMock.test('etl', ['*ATest']) >> new BuildResult(false, 'ATest failed')
		1 * sandboxBuildMock.runStaticChecks(['util']) >> new BuildResult(true, '')
		0 * _
		tests.text() == 'Failed.\nATest failed'
		staticChecks.text() == 'Passed.'
	}

	void "leaves other tools to the check"() {
		given:
		ClaudeReply.ToolAnswer toolAnswer = new ClaudeReply.ToolAnswer('t', 'Code', false)

		when:
		ClaudeReply.ToolAnswer answer = run('read_code', [file: 'A.java'])

		then:
		1 * stepCheckToolRunnerMock.run({ it.name() == 'read_code' }, INVESTIGATION, wikiRequestBudget) >> toolAnswer
		0 * _
		answer == toolAnswer
	}

	void "tells what is wrong with the input"() {
		when:
		ClaudeReply.ToolAnswer answer = run(name, input)

		then:
		0 * _
		answer.error()
		answer.text().contains(message)

		where:
		name                | input                                 | message
		'edit_file'         | [file: 'A.java', new_text: 'b']       | 'old_text is missing'
		'create_file'       | [content: 'b']                        | 'file is missing'
		'run_tests'         | [module: 'etl']                       | 'at least one test'
		'run_tests'         | [module: 'server', tests: ['*ATest']] | 'no module server'
		'run_static_checks' | [module: '../etl']                    | 'no module'
	}

	private ClaudeReply.ToolAnswer run(String name, Map<String, Object> input) {
		fixToolRunner.run(new ClaudeReply.ToolCall('t', name, JsonMapper.builder().build().valueToTree(input)), INVESTIGATION, wikiRequestBudget)
	}

}
