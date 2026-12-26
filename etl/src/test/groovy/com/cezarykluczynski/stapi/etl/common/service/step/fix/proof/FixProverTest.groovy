package com.cezarykluczynski.stapi.etl.common.service.step.fix.proof

import com.cezarykluczynski.stapi.etl.common.service.step.check.compare.Difference
import com.cezarykluczynski.stapi.etl.common.service.step.check.compare.DifferenceKind
import com.cezarykluczynski.stapi.etl.common.service.step.check.snapshot.EntityType
import com.cezarykluczynski.stapi.etl.common.service.step.fix.FixTask
import com.cezarykluczynski.stapi.etl.common.service.step.fix.AbstractFixTaskTest
import com.cezarykluczynski.stapi.etl.common.service.step.fix.repeat.StepRepeat
import com.cezarykluczynski.stapi.etl.common.service.step.fix.repeat.StepRepeater
import com.cezarykluczynski.stapi.etl.common.service.step.fix.sandbox.BuildResult
import com.cezarykluczynski.stapi.etl.common.service.step.fix.sandbox.SandboxBuild
import com.cezarykluczynski.stapi.etl.common.service.step.fix.workspace.FixWorkspace

class FixProverTest extends AbstractFixTaskTest {

	static final String STEP = 'CREATE_MAGAZINES'
	static final String LOG_PATTERN = 'WARN Parser: Oops'
	static final FixTask TASK = createFixTask()
	static final BuildResult PASSED = new BuildResult(true, '')
	static final Difference UNRELATED = difference('U', DifferenceKind.RECORD_REMOVED)

	FixWorkspace fixWorkspaceMock = Mock()
	SandboxBuild sandboxBuildMock = Mock()
	StepRepeater stepRepeaterMock = Mock()
	FixProver fixProver = new FixProver(fixWorkspaceMock, sandboxBuildMock, stepRepeaterMock)

	void "proves a change that corrects the problem and loses nothing"() {
		given:
		Difference improved = difference('I', DifferenceKind.VALUE_GAINED)

		when:
		FixProof fixProof = fixProver.prove(TASK, STEP, [] as Set)

		then:
		(1.._) * fixWorkspaceMock.changedFiles >> ['etl/src/A.java', 'etl/src/B.java', 'util/src/C.java']
		1 * sandboxBuildMock.runStaticChecks(['etl', 'util']) >> PASSED
		1 * sandboxBuildMock.test('etl', []) >> PASSED
		1 * sandboxBuildMock.test('util', []) >> PASSED
		1 * stepRepeaterMock.repeatOriginal(TASK, STEP) >> repeat([LOST, UNRELATED, EDITED], 5)
		1 * stepRepeaterMock.repeatChanged(TASK, STEP) >> repeat([UNRELATED, improved], 0)
		0 * _
		fixProof == new FixProof([], STEP, 1, [improved], [EDITED])
		fixProof.successful()
	}

	void "does not accept a change that corrects too little, or loses something"() {
		when:
		FixProof fixProof = fixProver.prove(TASK, STEP, [] as Set)

		then:
		(1.._) * fixWorkspaceMock.changedFiles >> ['etl/src/A.java']
		1 * sandboxBuildMock.runStaticChecks(['etl']) >> PASSED
		1 * sandboxBuildMock.test('etl', []) >> PASSED
		1 * stepRepeaterMock.repeatOriginal(TASK, STEP) >> repeat([LOST], 5)
		1 * stepRepeaterMock.repeatChanged(TASK, STEP) >> repeat(differences, logCount)
		0 * _
		!fixProof.successful()
		fixProof.problems().size() == 1
		fixProof.problems()[0].contains(problem)

		where:
		differences        | logCount | problem
		[LOST] | 0        | 'still there, 1 in total:'
		[UNRELATED]        | 0        | 'Your change lost this, 1 in total:'
		[]                 | 1        | 'L1 is still logged.'
	}

	void "does not accept a proof in which the problem never appeared"() {
		when:
		FixProof fixProof = fixProver.prove(TASK, STEP, [] as Set)

		then:
		(1.._) * fixWorkspaceMock.changedFiles >> ['etl/src/A.java']
		1 * sandboxBuildMock.runStaticChecks(['etl']) >> PASSED
		1 * sandboxBuildMock.test('etl', []) >> PASSED
		1 * stepRepeaterMock.repeatOriginal(TASK, STEP) >> repeat([UNRELATED], 0)
		0 * _
		fixProof.problems()[0].contains('first_step')
	}

	void "does not repeat steps when the build fails"() {
		when:
		FixProof fixProof = fixProver.prove(TASK, STEP, [] as Set)

		then:
		(1.._) * fixWorkspaceMock.changedFiles >> ['etl/src/A.java']
		1 * sandboxBuildMock.runStaticChecks(['etl']) >> staticChecks
		(0..1) * sandboxBuildMock.test('etl', []) >> new BuildResult(false, 'ATest')
		0 * _
		fixProof.problems() == [problem]

		where:
		staticChecks                         | problem
		new BuildResult(false, 'LineLength') | 'Static checks failed.\nLineLength'
		PASSED                               | 'Tests failed.\nATest'
	}

	void "tells when a step cannot be repeated"() {
		when:
		FixProof fixProof = fixProver.prove(TASK, STEP, [] as Set)

		then:
		(1.._) * fixWorkspaceMock.changedFiles >> ['etl/src/A.java']
		1 * sandboxBuildMock.runStaticChecks(['etl']) >> PASSED
		1 * sandboxBuildMock.test('etl', []) >> PASSED
		1 * stepRepeaterMock.repeatOriginal(TASK, STEP) >> original
		(0..1) * stepRepeaterMock.repeatChanged(TASK, STEP) >> new StepRepeat(STEP, 'Exit code 2', [], [:], [])
		0 * _
		fixProof.problems()[0].contains(problem)
		fixProof.problems()[0].contains('Exit code 2')

		where:
		original                                         | problem
		new StepRepeat(STEP, 'Exit code 2', [], [:], []) | 'without your change'
		repeat([LOST], 5)                    | 'with your change'
	}

	void "needs a change, and something to correct"() {
		when:
		FixProof fixProof = fixProver.prove(TASK, STEP, excludedGroups as Set)

		then:
		_ * fixWorkspaceMock.changedFiles >> []
		0 * _
		fixProof.problems() == [problem]

		where:
		excludedGroups | problem
		[]             | 'Nothing is changed.'
		['D1', 'L1']   | 'Nothing is left to correct.'
	}

	private static StepRepeat repeat(List<Difference> differences, int logCount) {
		new StepRepeat(STEP, null, differences, [(LOG_PATTERN): logCount], [])
	}

	private static Difference difference(String uid, DifferenceKind kind) {
		new Difference(EntityType.MAGAZINE, uid, uid, null, kind, null, null, null)
	}

}
