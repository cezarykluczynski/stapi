package com.cezarykluczynski.stapi.etl.common.service.step.check

import com.cezarykluczynski.stapi.etl.common.service.step.check.compare.Difference
import com.cezarykluczynski.stapi.etl.common.service.step.check.compare.DifferenceGroup
import com.cezarykluczynski.stapi.etl.common.service.step.check.compare.DifferenceKind
import com.cezarykluczynski.stapi.etl.common.service.step.check.difference.StepDifferences
import com.cezarykluczynski.stapi.etl.common.service.step.check.difference.StepDifferencesFinder
import com.cezarykluczynski.stapi.etl.common.service.step.check.investigation.InvestigationReport
import com.cezarykluczynski.stapi.etl.common.service.step.check.investigation.InvestigationResult
import com.cezarykluczynski.stapi.etl.common.service.step.check.investigation.StepInvestigation
import com.cezarykluczynski.stapi.etl.common.service.step.check.investigation.StepInvestigator
import com.cezarykluczynski.stapi.etl.common.service.step.check.log.StepLogCollector
import com.cezarykluczynski.stapi.etl.common.service.step.check.snapshot.ApiSnapshotException
import com.cezarykluczynski.stapi.etl.common.service.step.check.snapshot.EntityType
import com.cezarykluczynski.stapi.etl.common.service.step.check.snapshot.ReleaseSnapshotProvider
import com.cezarykluczynski.stapi.etl.configuration.job.properties.StepProperties
import com.cezarykluczynski.stapi.etl.configuration.job.properties.StepToStepPropertiesProvider
import org.springframework.batch.core.step.StepExecution
import spock.lang.Specification
import tools.jackson.databind.json.JsonMapper

import java.time.LocalDate

class StepCheckExecutorTest extends Specification {

	static final String STEP_NAME = 'CREATE_STAFF'
	static final String FILE_NAME = 'step_05_CREATE_STAFF.check.json'
	static final String VERSION = '2026-12'
	static final Difference DIFFERENCE = new Difference(EntityType.STAFF, 'ST1', 'Name', 'gender', DifferenceKind.VALUE_CHANGED, 'M', 'F', null)

	StepCheckProperties stepCheckProperties
	ReleaseSnapshotProvider releaseSnapshotProviderMock
	StepDifferencesFinder stepDifferencesFinderMock
	StepInvestigationFactory stepInvestigationFactoryMock
	StepInvestigator stepInvestigatorMock
	StepLogCollector stepLogCollectorMock
	StepCheckReportFormatter stepCheckReportFormatterMock
	StepCheckStore stepCheckStoreMock
	StepCheckCosts stepCheckCostsMock
	StepExecution stepExecution
	StepDifferences stepDifferences
	JsonMapper jsonMapper
	StepCheckExecutor stepCheckExecutor

	void setup() {
		stepCheckProperties = new StepCheckProperties(enabled: true)
		releaseSnapshotProviderMock = Mock()
		stepDifferencesFinderMock = Mock()
		stepInvestigationFactoryMock = Mock()
		stepInvestigatorMock = Mock()
		stepLogCollectorMock = Mock()
		StepToStepPropertiesProvider stepToStepPropertiesProviderStub = Stub(StepToStepPropertiesProvider) {
			provide() >> [(STEP_NAME): new StepProperties(order: 5)]
		}
		stepCheckReportFormatterMock = Mock()
		stepCheckStoreMock = Mock()
		stepCheckCostsMock = Mock()
		stepExecution = Stub(StepExecution) {
			getStepName() >> STEP_NAME
		}
		stepDifferences = new StepDifferences([DIFFERENCE], 3, 10, [:])
		jsonMapper = JsonMapper.builder().build()
		stepCheckExecutor = new StepCheckExecutor(stepCheckProperties, releaseSnapshotProviderMock, stepDifferencesFinderMock,
				stepInvestigationFactoryMock, stepInvestigatorMock, stepLogCollectorMock, stepToStepPropertiesProviderStub, stepCheckReportFormatterMock,
				stepCheckStoreMock, stepCheckCostsMock, jsonMapper)
	}

	void "does nothing when disabled"() {
		given:
		stepCheckProperties.enabled = false

		when:
		boolean continues = stepCheckExecutor.execute(stepExecution)

		then:
		0 * _
		continues
	}

	void "investigates differences, saves the result, and stops the ETL when the report says so"() {
		given:
		InvestigationReport investigationReport = report(needsCodeChange)
		StepInvestigation stepInvestigation = investigation([group()])
		StepCheckResult saved = null

		when:
		boolean continues = stepCheckExecutor.execute(stepExecution)

		then:
		1 * releaseSnapshotProviderMock.provideVersion() >> VERSION
		1 * stepDifferencesFinderMock.find(STEP_NAME, VERSION) >> stepDifferences
		1 * stepInvestigationFactoryMock.create(stepExecution, STEP_NAME, VERSION, stepDifferences) >> stepInvestigation
		1 * stepInvestigatorMock.investigate(stepInvestigation) >> new InvestigationResult(investigationReport, null, 5, 0.36d)
		2 * stepCheckCostsMock.total >> 0 >> 0.36d
		1 * stepCheckCostsMock.add(0.36d)
		1 * stepLogCollectorMock.patterns >> ['WARN A: #': 2]
		1 * stepDifferencesFinderMock.markReported(stepDifferences)
		1 * stepLogCollectorMock.reset()
		1 * stepCheckStoreMock.save(FILE_NAME, _ as byte[]) >> { String name, byte[] content ->
			saved = jsonMapper.readValue(content, StepCheckResult)
		}
		(needsCodeChange ? 1 : 0) * stepCheckReportFormatterMock.format(_ as StepCheckResult) >> 'Text'
		(needsCodeChange ? 1 : 0) * stepCheckStoreMock.save('problem.txt', 'Text'.bytes)
		0 * _
		continues == !needsCodeChange
		saved == new StepCheckResult(1, STEP_NAME, 5, needsCodeChange, investigationReport, null, [DIFFERENCE], 3, ['WARN A: #': 2], 5, 0.36d)

		where:
		needsCodeChange << [true, false]
	}

	void "does not ask Claude when there is nothing to investigate"() {
		when:
		boolean continues = stepCheckExecutor.execute(stepExecution)

		then:
		1 * releaseSnapshotProviderMock.provideVersion() >> VERSION
		1 * stepDifferencesFinderMock.find(STEP_NAME, VERSION) >> stepDifferences
		1 * stepInvestigationFactoryMock.create(stepExecution, STEP_NAME, VERSION, stepDifferences) >> investigation([])
		1 * stepLogCollectorMock.patterns >> [:]
		1 * stepDifferencesFinderMock.markReported(stepDifferences)
		1 * stepLogCollectorMock.reset()
		1 * stepCheckStoreMock.save(FILE_NAME, _ as byte[])
		0 * _
		continues
	}

	void "keeps differences for the next check when the investigation failed, or the cost limit was reached"() {
		given:
		stepCheckProperties.claude.maxTotalCost = 1
		releaseSnapshotProviderMock.provideVersion() >> VERSION
		stepDifferencesFinderMock.find(STEP_NAME, VERSION) >> stepDifferences
		stepInvestigationFactoryMock.create(stepExecution, STEP_NAME, VERSION, stepDifferences) >> investigation([group()])
		stepLogCollectorMock.patterns >> [:]
		List<String> failures = []

		when:
		boolean firstContinues = stepCheckExecutor.execute(stepExecution)
		boolean secondContinues = stepCheckExecutor.execute(stepExecution)

		then:
		2 * stepCheckCostsMock.total >> 0 >> 1.2d
		1 * stepInvestigatorMock.investigate(_ as StepInvestigation) >> InvestigationResult.ofFailure('No answer', 3, 1.2d)
		1 * stepCheckCostsMock.add(1.2d)
		0 * stepDifferencesFinderMock.markReported(_)
		0 * stepLogCollectorMock.reset()
		2 * stepCheckStoreMock.save(FILE_NAME, _ as byte[]) >> { String name, byte[] content ->
			failures << jsonMapper.readValue(content, StepCheckResult).failure()
		}
		firstContinues
		secondContinues
		failures == ['No answer', 'The cost limit of all checks is reached']
	}

	void "never stops the ETL when the check itself fails, even when its result cannot be saved"() {
		when:
		boolean continues = stepCheckExecutor.execute(stepExecution)

		then:
		1 * releaseSnapshotProviderMock.provideVersion() >> { throw new ApiSnapshotException('Could not read') }
		1 * stepLogCollectorMock.patterns >> [:]
		1 * stepCheckStoreMock.save(FILE_NAME, _ as byte[]) >> { throw new IllegalStateException('No place') }
		0 * _
		continues
	}

	private static InvestigationReport report(boolean needsCodeChange) {
		new InvestigationReport('Summary', InvestigationReport.Verdict.ATTENTION, [new InvestigationReport.Finding(['D1'],
				InvestigationReport.Cause.CODE_PROBLEM, InvestigationReport.Data.WRONG, needsCodeChange, 'Why', 1)])
	}

	private static DifferenceGroup group() {
		new DifferenceGroup('D1', EntityType.STAFF, 'gender', DifferenceKind.VALUE_CHANGED, null, [DIFFERENCE])
	}

	private static StepInvestigation investigation(List<DifferenceGroup> differenceGroups) {
		new StepInvestigation(STEP_NAME, 5, 43, STEP_NAME, 'abc1234', VERSION, LocalDate.of(2026, 12, 1), 1, 1, 10, 'PASSED', differenceGroups, 3, [], [])
	}

}
