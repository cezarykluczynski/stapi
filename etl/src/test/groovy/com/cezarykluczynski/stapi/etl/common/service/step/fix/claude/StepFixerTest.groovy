package com.cezarykluczynski.stapi.etl.common.service.step.fix.claude

import com.cezarykluczynski.stapi.etl.common.service.step.check.StepCheckProperties
import com.cezarykluczynski.stapi.etl.common.service.step.check.investigation.ClaudeConversation
import com.cezarykluczynski.stapi.etl.common.service.step.check.investigation.ClaudeConversationFactory
import com.cezarykluczynski.stapi.etl.common.service.step.check.investigation.ClaudeInstructions
import com.cezarykluczynski.stapi.etl.common.service.step.check.investigation.ClaudeReply
import com.cezarykluczynski.stapi.etl.common.service.step.check.investigation.StepInvestigation
import com.cezarykluczynski.stapi.etl.common.service.step.check.tool.WikiRequestBudget
import com.cezarykluczynski.stapi.etl.common.service.step.fix.FixTask
import com.cezarykluczynski.stapi.etl.common.service.step.fix.AbstractFixTaskTest
import com.cezarykluczynski.stapi.etl.common.service.step.fix.StepFixProperties
import com.cezarykluczynski.stapi.etl.common.service.step.fix.proof.FixProof
import com.cezarykluczynski.stapi.etl.common.service.step.fix.proof.FixProver
import com.cezarykluczynski.stapi.etl.configuration.job.properties.StepProperties
import com.cezarykluczynski.stapi.etl.configuration.job.properties.StepToStepPropertiesProvider
import tools.jackson.databind.json.JsonMapper

class StepFixerTest extends AbstractFixTaskTest {

	static final FixTask TASK = createFixTask()
	static final StepInvestigation INVESTIGATION = TASK.stepInvestigation()
	static final String STEP = 'CREATE_MAGAZINES'
	static final Map<String, Object> SUBMISSION = [title: 'Keep magazines', description: 'All of them']
	static final FixProof PROOF = new FixProof([], STEP, 1, [], [])
	static final FixProof FAILED_PROOF = new FixProof(['Tests failed.'], STEP, 0, [], [])

	ClaudeInstructions claudeInstructions = new ClaudeInstructions('System', [], 'high')
	ClaudeConversationFactory claudeConversationFactoryMock = Mock()
	StepFixResources stepFixResources = Stub()
	FixToolRunner fixToolRunnerMock = Mock()
	FixProver fixProverMock = Mock()
	StepFixProperties stepFixProperties = new StepFixProperties()
	StepToStepPropertiesProvider stepToStepPropertiesProvider = Stub()
	ClaudeConversation claudeConversationMock = Mock()
	StepFixer stepFixer = new StepFixer(claudeConversationFactoryMock, stepFixResources, fixToolRunnerMock, fixProverMock, stepFixProperties,
			new StepCheckProperties(), stepToStepPropertiesProvider, JsonMapper.builder().build())

	void setup() {
		stepFixResources.claudeInstructions >> claudeInstructions
		stepToStepPropertiesProvider.provide() >> [CREATE_BOOKS: new StepProperties(order: 25), (STEP): new StepProperties(order: 28),
				CREATE_LITERATURE: new StepProperties(order: 29)]
	}

	void "answers tools until a change is proven"() {
		given:
		ClaudeReply.ToolCall edit = toolCall('edit_file')
		ClaudeReply.ToolAnswer edited = new ClaudeReply.ToolAnswer('t', 'Changed.', false)
		List<ClaudeReply.ToolAnswer> refusal = null

		when:
		FixOutcome fixOutcome = fix()

		then:
		1 * claudeConversationFactoryMock.create(claudeInstructions, 'Hello') >> claudeConversationMock
		1 * claudeConversationMock.start() >> reply(edit)
		1 * fixToolRunnerMock.run(edit, INVESTIGATION, _ as WikiRequestBudget) >> edited
		1 * claudeConversationMock.answer([edited], null) >> reply(toolCall(StepFixer.SUBMIT_FIX, SUBMISSION))
		1 * fixProverMock.prove(TASK, STEP, [] as Set, false) >> FAILED_PROOF
		1 * claudeConversationMock.answer(_ as List, null) >> { List answers, String note ->
			refusal = answers
			reply(toolCall(StepFixer.SUBMIT_FIX, SUBMISSION + [first_step: 'CREATE_BOOKS', losses_explained: true,
					not_corrected: [[group: 'L1', reason: 'Harmless']]]))
		}
		1 * fixProverMock.prove(TASK, 'CREATE_BOOKS', ['L1'] as Set, true) >> PROOF
		0 * _
		refusal[0].error()
		refusal[0].text().normalize() == 'Not proven. Tests failed.\nYou can submit 2 more times.'
		fixOutcome == new FixOutcome(new FixSubmission('Keep magazines', 'All of them', 'CREATE_BOOKS', true,
				[new FixSubmission.NotCorrected('L1', 'Harmless')]), PROOF, null, 3, 1.5d)
	}

	void "gives up after the last proof, without asking Claude again"() {
		given:
		stepFixProperties.maxProofs = 1

		when:
		FixOutcome fixOutcome = fix()

		then:
		1 * claudeConversationFactoryMock.create(*_) >> claudeConversationMock
		1 * claudeConversationMock.start() >> reply(toolCall(StepFixer.SUBMIT_FIX, SUBMISSION))
		1 * fixProverMock.prove(*_) >> FAILED_PROOF
		0 * _
		fixOutcome.fixSubmission() == null
		fixOutcome.reason().contains('Tests failed.')
	}

	void "returns incomplete submissions without a proof"() {
		given:
		List<ClaudeReply.ToolAnswer> answers = null

		when:
		FixOutcome fixOutcome = fix()

		then:
		1 * claudeConversationFactoryMock.create(*_) >> claudeConversationMock
		1 * claudeConversationMock.start() >> reply(toolCall(StepFixer.SUBMIT_FIX, input))
		1 * claudeConversationMock.answer(_ as List, null) >> { List toolAnswers, String note ->
			answers = toolAnswers
			reply(toolCall(StepFixer.REPORT_NO_FIX, [reason: 'The wiki changed.']))
		}
		0 * _
		answers[0].error()
		answers[0].text().contains(message)
		fixOutcome == FixOutcome.ofReason('The wiki changed.', 2, 1d)

		where:
		input                                                         | message
		[title: 'Keep magazines']                                     | 'title and a description'
		SUBMISSION + [first_step: 'CREATE_LITERATURE']                | 'not a step that runs before'
		SUBMISSION + [first_step: 'CREATE_NOTHING']                   | 'not a step that runs before'
		SUBMISSION + [not_corrected: [[group: 'D1']]]                 | 'needs a reason'
		SUBMISSION + [not_corrected: 'D1']                            | 'NotCorrected'
	}

	void "ends when Claude stops, or submits nothing"() {
		when:
		FixOutcome fixOutcome = fix()

		then:
		1 * claudeConversationFactoryMock.create(*_) >> claudeConversationMock
		1 * claudeConversationMock.start() >> new ClaudeReply(stopReason, [], 0.5d)
		reminders * claudeConversationMock.say(_ as String) >> new ClaudeReply(stopReason, [], 0.5d)
		0 * _
		fixOutcome == FixOutcome.ofReason(reason, reminders + 1, 0.5d * (reminders + 1))

		where:
		stopReason | reminders | reason
		'refusal'  | 0         | 'Claude stopped with refusal'
		'end_turn' | 2         | 'Claude did not submit anything'
	}

	void "warns before the cost limit, once, and stops at the limits"() {
		given:
		stepFixProperties.maxCost = maxCost
		stepFixProperties.maxRequests = maxRequests

		when:
		FixOutcome fixOutcome = fix()

		then:
		1 * claudeConversationFactoryMock.create(*_) >> claudeConversationMock
		1 * claudeConversationMock.start() >> reply(toolCall('read_code'))
		(1.._) * fixToolRunnerMock.run(*_) >> new ClaudeReply.ToolAnswer('t', 'A', false)
		warnings * claudeConversationMock.answer(_ as List, _ as String) >> reply(toolCall('read_code'))
		(1.._) * claudeConversationMock.answer(_ as List, null) >> reply(toolCall('read_code'))
		0 * _
		fixOutcome.reason().contains(reason)

		where:
		maxCost | maxRequests | warnings | reason
		1.3d    | 50          | 1        | 'cost limit'
		100d    | 3           | 0        | 'request limit'
	}

	void "keeps the cost when something breaks"() {
		when:
		FixOutcome fixOutcome = fix()

		then:
		1 * claudeConversationFactoryMock.create(*_) >> claudeConversationMock
		1 * claudeConversationMock.start() >> reply(toolCall(StepFixer.SUBMIT_FIX, SUBMISSION))
		1 * fixProverMock.prove(*_) >> { throw new IllegalStateException('Disk full') }
		0 * _
		fixOutcome.reason().contains('Disk full')
		fixOutcome.cost() == 0.5d
	}

	private FixOutcome fix() {
		stepFixer.fix(TASK, INVESTIGATION, 'Hello')
	}

	private static ClaudeReply reply(ClaudeReply.ToolCall toolCall) {
		new ClaudeReply('tool_use', [toolCall], 0.5d)
	}

	private static ClaudeReply.ToolCall toolCall(String name, Map<String, Object> input = [:]) {
		new ClaudeReply.ToolCall('t', name, JsonMapper.builder().build().valueToTree(input))
	}

}
