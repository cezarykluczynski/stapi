package com.cezarykluczynski.stapi.etl.common.service.step.fix.repeat

import com.cezarykluczynski.stapi.etl.common.service.step.check.StepCheckResult
import com.cezarykluczynski.stapi.etl.common.service.step.check.compare.Difference
import com.cezarykluczynski.stapi.etl.common.service.step.check.compare.DifferenceKind
import com.cezarykluczynski.stapi.etl.common.service.step.check.difference.StepDifferences
import com.cezarykluczynski.stapi.etl.common.service.step.check.difference.StepDifferencesFinder
import com.cezarykluczynski.stapi.etl.common.service.step.check.snapshot.EntityType
import com.cezarykluczynski.stapi.etl.common.service.step.check.snapshot.ReleaseSnapshotProvider
import com.cezarykluczynski.stapi.etl.common.service.step.fix.FixTask
import com.cezarykluczynski.stapi.etl.common.service.step.fix.sandbox.BuildResult
import com.cezarykluczynski.stapi.etl.common.service.step.fix.sandbox.SandboxBuild
import com.cezarykluczynski.stapi.etl.common.service.step.fix.sandbox.SandboxResult
import com.cezarykluczynski.stapi.etl.configuration.job.properties.StepProperties
import com.cezarykluczynski.stapi.etl.configuration.job.properties.StepToStepPropertiesProvider
import spock.lang.Specification

class StepRepeaterTest extends Specification {

	static final String STEP = 'CREATE_MAGAZINES'
	static final String EARLIER_STEP = 'CREATE_MAGAZINE_SERIES'
	static final FixTask TASK = new FixTask(new StepCheckResult(1, STEP, 28, true, null, null, [], 0, [:], 1, 0), null)
	static final Difference DIFFERENCE = new Difference(EntityType.MAGAZINE, 'A', 'Trek', null, DifferenceKind.RECORD_REMOVED, null, null, null)

	StepToStepPropertiesProvider stepToStepPropertiesProvider = Stub()
	SandboxBuild sandboxBuildMock = Mock()
	SandboxDatabase sandboxDatabaseMock = Mock()
	SandboxSourceData sandboxSourceDataMock = Mock()
	SandboxApplication sandboxApplicationMock = Mock()
	StepDifferencesFinder stepDifferencesFinderMock = Mock()
	ReleaseSnapshotProvider releaseSnapshotProviderMock = Mock()
	StepRepeater stepRepeater = new StepRepeater(stepToStepPropertiesProvider, sandboxBuildMock, sandboxDatabaseMock,
			sandboxSourceDataMock, sandboxApplicationMock, stepDifferencesFinderMock, releaseSnapshotProviderMock, new RepeatLogReader())

	void setup() {
		stepToStepPropertiesProvider.provide() >> [(EARLIER_STEP): new StepProperties(order: 27), (STEP): new StepProperties(order: 28)]
	}

	void "repeats steps with the original code, once for each first step"() {
		when:
		stepRepeater.buildOriginal()
		StepRepeat stepRepeat = stepRepeater.repeatOriginal(TASK, EARLIER_STEP)
		StepRepeat sameRepeat = stepRepeater.repeatOriginal(TASK, EARLIER_STEP)

		then:
		1 * sandboxBuildMock.buildApplication('original.war') >> new BuildResult(true, '')

		then:
		1 * sandboxApplicationMock.stopServer()

		then:
		1 * sandboxDatabaseMock.restoreBefore(27)
		1 * sandboxSourceDataMock.restore()

		then:
		1 * sandboxApplicationMock.runSteps('original.war', 2) >> new SandboxResult(4, ['a line'])

		then:
		1 * sandboxApplicationMock.startServer('original.war')
		1 * releaseSnapshotProviderMock.provideVersion() >> '2026-12'
		1 * stepDifferencesFinderMock.find(STEP, '2026-12') >> new StepDifferences([DIFFERENCE], 0, 1, [:])
		0 * _
		stepRepeat == new StepRepeat(EARLIER_STEP, null, false, [DIFFERENCE], [:], ['a line'])
		sameRepeat.is(stepRepeat)
	}

	void "tells why the changed code cannot be repeated"() {
		when:
		StepRepeat stepRepeat = stepRepeater.repeatChanged(TASK, STEP)

		then:
		1 * sandboxBuildMock.buildApplication('changed.war') >> new BuildResult(false, 'Does not compile')
		0 * _
		stepRepeat.failure() == 'Does not compile'

		when:
		stepRepeat = stepRepeater.repeatChanged(TASK, STEP)

		then:
		1 * sandboxBuildMock.buildApplication('changed.war') >> new BuildResult(true, '')
		1 * sandboxApplicationMock.stopServer()
		1 * sandboxDatabaseMock.restoreBefore(28)
		1 * sandboxSourceDataMock.restore()
		1 * sandboxApplicationMock.runSteps('changed.war', 1) >> new SandboxResult(exitCode, ['some INFO line', 'some ERROR line'])
		(stepFailed ? 1 : 0) * sandboxApplicationMock.startServer('changed.war')
		0 * _
		stepRepeat.failure().contains(failure)
		stepRepeat.log().size() == 2
		stepRepeat.stepFailed() == stepFailed

		where:
		exitCode | stepFailed | failure
		2        | true       | 'exit code 2'
		1        | false      | 'some ERROR line'
		null     | false      | 'in time'
	}

	void "needs an application to compare with"() {
		when:
		stepRepeater.buildOriginal()

		then:
		1 * sandboxBuildMock.buildApplication('original.war') >> new BuildResult(false, 'Does not compile')
		0 * _
		thrown(IllegalStateException)
	}

}
