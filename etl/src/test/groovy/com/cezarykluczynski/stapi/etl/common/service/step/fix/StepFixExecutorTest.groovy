package com.cezarykluczynski.stapi.etl.common.service.step.fix

import com.cezarykluczynski.stapi.etl.common.service.step.check.investigation.StepInvestigation
import com.cezarykluczynski.stapi.etl.common.service.step.fix.claude.FixOutcome
import com.cezarykluczynski.stapi.etl.common.service.step.fix.claude.FixPromptFactory
import com.cezarykluczynski.stapi.etl.common.service.step.fix.claude.FixSubmission
import com.cezarykluczynski.stapi.etl.common.service.step.fix.claude.StepFixer
import com.cezarykluczynski.stapi.etl.common.service.step.fix.proof.FixProof
import com.cezarykluczynski.stapi.etl.common.service.step.fix.repeat.StepRepeat
import com.cezarykluczynski.stapi.etl.common.service.step.fix.repeat.StepRepeater
import com.cezarykluczynski.stapi.etl.common.service.step.fix.workspace.FixWorkspace

import java.time.LocalDate

class StepFixExecutorTest extends AbstractFixTaskTest {

	static final FixTask TASK = createFixTask()
	static final String STEP = 'CREATE_MAGAZINES'
	static final StepRepeat ORIGINAL = new StepRepeat(STEP, null, false, [], [:], ['a line'])

	StepFixProperties stepFixProperties = new StepFixProperties()
	FixTaskFactory fixTaskFactoryMock = Mock()
	FixWorkspace fixWorkspaceMock = Mock()
	StepRepeater stepRepeaterMock = Mock()
	FixPromptFactory fixPromptFactoryMock = Mock()
	StepFixer stepFixerMock = Mock()
	StepFixStore stepFixStoreMock = Mock()
	StepFixExecutor stepFixExecutor = new StepFixExecutor(stepFixProperties, fixTaskFactoryMock, fixWorkspaceMock, stepRepeaterMock,
			fixPromptFactoryMock, stepFixerMock, stepFixStoreMock)

	void "repeats the step, lets Claude correct the code, and saves the change"() {
		given:
		FixSubmission fixSubmission = new FixSubmission('Title', 'Text', null, false, [new FixSubmission.NotCorrected('L1', 'Harmless')])
		FixProof fixProof = new FixProof([], STEP, 1, [EDITED], [])

		when:
		boolean successful = stepFixExecutor.execute()

		then:
		1 * fixTaskFactoryMock.create() >> TASK
		1 * stepFixStoreMock.count(TASK.check()) >> 0
		1 * stepFixStoreMock.totalCost >> 0
		1 * fixWorkspaceMock.create() >> 'abc'

		then:
		1 * stepRepeaterMock.buildOriginal()

		then:
		1 * stepRepeaterMock.repeatOriginal(TASK, STEP) >> ORIGINAL
		1 * fixPromptFactoryMock.create(TASK, 'abc', ORIGINAL) >> 'Hello'
		1 * stepFixerMock.fix(TASK, { it.log() == ['a line'] }, 'Hello') >> new FixOutcome(fixSubmission, fixProof, null, 5, 1.5d)
		1 * stepFixStoreMock.addCost(1.5d)
		1 * fixWorkspaceMock.changedFiles >> ['etl/src/A.java']
		1 * fixWorkspaceMock.createPatch() >> 'patch'
		1 * stepFixStoreMock.save(new StepFixResult(1, STEP, 28, true, null, 'abc', 'Title', 'Text', fixSubmission.notCorrected(), ['etl/src/A.java'],
				new StepFixResult.Proof(false, STEP, 1, [EDITED], []), 5, 1.5d), 'patch')
		0 * _
		successful
	}

	void "saves why there is no change"() {
		when:
		boolean successful = stepFixExecutor.execute()

		then:
		1 * fixTaskFactoryMock.create() >> TASK
		1 * stepFixStoreMock.count(_) >> 0
		1 * stepFixStoreMock.totalCost >> 0
		1 * fixWorkspaceMock.create() >> 'abc'
		1 * stepRepeaterMock.buildOriginal()
		1 * stepRepeaterMock.repeatOriginal(TASK, STEP) >> repeat
		calls * fixPromptFactoryMock.create(*_) >> 'Hello'
		calls * stepFixerMock.fix(*_) >> FixOutcome.ofReason('The wiki changed.', 5, 1.5d)
		calls * stepFixStoreMock.addCost(1.5d)
		1 * fixWorkspaceMock.createPatch() >> patch
		1 * stepFixStoreMock.save({ !it.successful() && it.reason() == reason && it.commit() == 'abc' }, savedPatch)
		0 * _
		!successful

		where:
		repeat                                           | calls | patch     | savedPatch | reason
		ORIGINAL                                         | 1     | 'patch\n' | 'patch\n'  | 'The wiki changed.'
		new StepRepeat(STEP, 'Exit code 2', false, [], [:], []) | 0     | ''        | null       | 'The step could not be repeated. Exit code 2'
	}

	void "respects the limits"() {
		when:
		boolean successful = stepFixExecutor.execute()

		then:
		1 * fixTaskFactoryMock.create() >> TASK
		1 * stepFixStoreMock.count(_) >> count
		_ * stepFixStoreMock.totalCost >> 50
		1 * stepFixStoreMock.save({ it.reason().contains(reason) }, null)
		0 * _
		!successful

		where:
		count | reason
		3     | 'as often as allowed'
		2     | 'cost limit'
	}

	void "saves unexpected failures"() {
		when:
		boolean successful = stepFixExecutor.execute()

		then:
		1 * fixTaskFactoryMock.create() >> TASK
		1 * stepFixStoreMock.count(_) >> 0
		1 * stepFixStoreMock.totalCost >> 0
		1 * fixWorkspaceMock.create() >> { throw new IllegalArgumentException('No repository') }
		1 * stepFixStoreMock.save({ it.reason().contains('No repository') }, null)
		0 * _
		!successful
	}

	void "does nothing when no change in the code would help"() {
		given:
		StepInvestigation stepInvestigation = new StepInvestigation(STEP, 28, 43, null, null, null, LocalDate.EPOCH, 0, 0, null, null, [], 0, [], [])

		when:
		boolean successful = stepFixExecutor.execute()

		then:
		1 * fixTaskFactoryMock.create() >> new FixTask(createCheck([]), stepInvestigation)
		1 * stepFixStoreMock.save({ it.reason().contains('found nothing') }, null)
		0 * _
		!successful
	}

	void "corrects a step that failed, when it fails again"() {
		given:
		FixTask fixTask = createFixTaskOfFailedStep()
		StepRepeat original = new StepRepeat(STEP, 'Exit code 2', true, [], [:], [])
		FixSubmission fixSubmission = new FixSubmission('Title', 'Text', null, true, [])

		when:
		boolean successful = stepFixExecutor.execute()

		then:
		1 * fixTaskFactoryMock.create() >> fixTask
		1 * stepFixStoreMock.count(_) >> 0
		1 * stepFixStoreMock.totalCost >> 0
		1 * fixWorkspaceMock.create() >> 'abc'
		1 * stepRepeaterMock.buildOriginal()
		1 * stepRepeaterMock.repeatOriginal(fixTask, STEP) >> original
		1 * fixPromptFactoryMock.create(fixTask, 'abc', original) >> 'Hello'
		1 * stepFixerMock.fix(fixTask, _, 'Hello') >> new FixOutcome(fixSubmission, new FixProof([], STEP, 0, [LOST], []), null, 5, 1.5d)
		1 * stepFixStoreMock.addCost(1.5d)
		1 * fixWorkspaceMock.changedFiles >> ['etl/src/A.java']
		1 * fixWorkspaceMock.createPatch() >> 'patch'
		1 * stepFixStoreMock.save({ it.proof() == new StepFixResult.Proof(true, STEP, 0, [LOST], []) }, 'patch')
		0 * _
		successful
	}

	void "does not ask Claude when a step that failed does not fail again, or cannot be repeated"() {
		given:
		FixTask fixTask = createFixTaskOfFailedStep()

		when:
		boolean successful = stepFixExecutor.execute()

		then:
		1 * fixTaskFactoryMock.create() >> fixTask
		1 * stepFixStoreMock.count(_) >> 0
		1 * stepFixStoreMock.totalCost >> 0
		1 * fixWorkspaceMock.create() >> 'abc'
		1 * stepRepeaterMock.buildOriginal()
		1 * stepRepeaterMock.repeatOriginal(fixTask, STEP) >> repeat
		1 * fixWorkspaceMock.createPatch() >> ''
		1 * stepFixStoreMock.save({ it.reason().contains(reason) }, null)
		0 * _
		!successful

		where:
		repeat                                                      | reason
		ORIGINAL                                                    | 'did not fail'
		new StepRepeat(STEP, 'Not in time.', false, [], [:], [])    | 'could not be repeated. Not in time.'
	}

}
