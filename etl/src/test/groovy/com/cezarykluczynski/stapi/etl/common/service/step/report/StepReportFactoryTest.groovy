package com.cezarykluczynski.stapi.etl.common.service.step.report

import com.cezarykluczynski.stapi.etl.common.service.step.diff.StepDiff
import com.cezarykluczynski.stapi.etl.common.service.step.diff.StepDiffProperties
import com.cezarykluczynski.stapi.etl.common.service.step.diff.StepDiffProvider
import com.cezarykluczynski.stapi.etl.configuration.job.properties.StepProperties
import com.cezarykluczynski.stapi.etl.configuration.job.properties.StepToStepPropertiesProvider
import com.cezarykluczynski.stapi.etl.configuration.job.success.PreviousStepSuccessValidator
import com.cezarykluczynski.stapi.etl.configuration.job.success.StepSuccessParameters
import com.cezarykluczynski.stapi.etl.configuration.job.success.StepValidation
import com.cezarykluczynski.stapi.etl.mediawiki.statistics.PageFetchEvent
import com.cezarykluczynski.stapi.etl.mediawiki.statistics.PageFetchStatistics
import org.springframework.batch.core.BatchStatus
import org.springframework.batch.core.step.StepExecution
import spock.lang.Specification

import java.time.LocalDateTime
import java.time.ZoneId

class StepReportFactoryTest extends Specification {

	static final String STEP_NAME = 'CREATE_COMPANIES'
	static final LocalDateTime START_TIME = LocalDateTime.of(2026, 12, 17, 18, 32, 14)
	static final StepSuccessParameters LIMITS = StepSuccessParameters.builder().maxEntriesRemoved(2).build()

	StepToStepPropertiesProvider stepToStepPropertiesProviderMock
	PreviousStepSuccessValidator previousStepSuccessValidatorMock
	StepDiffProvider stepDiffProviderMock
	PageFetchStatistics pageFetchStatistics
	StepReportFactory stepReportFactory
	StepExecution stepExecution

	void setup() {
		stepToStepPropertiesProviderMock = Mock()
		previousStepSuccessValidatorMock = Mock()
		stepDiffProviderMock = Mock()
		pageFetchStatistics = new PageFetchStatistics()
		stepReportFactory = new StepReportFactory(stepToStepPropertiesProviderMock, previousStepSuccessValidatorMock, stepDiffProviderMock,
				new StepDiffProperties(previousVersionUrl: 'https://stapi.co/'), pageFetchStatistics)
		stepExecution = new StepExecution(STEP_NAME, null)
		stepExecution.startTime = START_TIME
		stepExecution.lastUpdated = START_TIME.plusMinutes(9)
		stepExecution.readCount = 849
		stepExecution.writeCount = 807
	}

	void "creates report with diff and validation of a completed step"() {
		given:
		stepExecution.status = BatchStatus.COMPLETED
		StepValidation stepValidation = new StepValidation(StepValidation.Outcome.FAILED, false, true, LIMITS)
		pageFetchStatistics.record(PageFetchEvent.PARSE_REQUEST)
		pageFetchStatistics.addWikiMillis(1500)

		when:
		StepReport stepReport = stepReportFactory.create(stepExecution)

		then:
		1 * stepToStepPropertiesProviderMock.provide() >> [(STEP_NAME): new StepProperties(order: 1)]
		1 * previousStepSuccessValidatorMock.validate(stepExecution) >> stepValidation
		1 * previousStepSuccessValidatorMock.stopsEtl(stepValidation) >> true
		1 * stepDiffProviderMock.provide(stepExecution) >> new StepDiff(STEP_NAME, ['Trek'], ['YouTube', 'Arc Games'], 700, 807)
		0 * _
		stepReport.formatVersion() == 1
		stepReport.stepName() == STEP_NAME
		stepReport.stepOrder() == 1
		stepReport.status() == 'COMPLETED'
		stepReport.startedAt() == START_TIME.atZone(ZoneId.systemDefault()).toInstant()
		stepReport.finishedAt() == START_TIME.plusMinutes(9).atZone(ZoneId.systemDefault()).toInstant()
		stepReport.readCount() == 849
		stepReport.writeCount() == 807
		stepReport.failures() == []
		stepReport.diff() == new StepReport.Diff('https://stapi.co/', 700, 807, ['Trek'], ['YouTube', 'Arc Games'])
		stepReport.validation() == stepValidation
		stepReport.stopsEtl()
		stepReport.pageFetches().keySet() as List == PageFetchEvent.values()*.name()
		stepReport.pageFetches()['PARSE_REQUEST'] == 1L
		stepReport.wikiMillis() == 1500
	}

	void "creates report without diff when it is unavailable"() {
		given:
		stepExecution.status = BatchStatus.COMPLETED
		StepValidation stepValidation = StepValidation.notValidated(StepValidation.Outcome.UNAVAILABLE)

		when:
		StepReport stepReport = stepReportFactory.create(stepExecution)

		then:
		1 * stepToStepPropertiesProviderMock.provide() >> [(STEP_NAME): new StepProperties(order: 1)]
		1 * previousStepSuccessValidatorMock.validate(stepExecution) >> stepValidation
		1 * previousStepSuccessValidatorMock.stopsEtl(stepValidation) >> false
		0 * _
		stepReport.diff() == null
		stepReport.validation() == stepValidation
		!stepReport.stopsEtl()
	}

	void "creates report of a failed step, with causes, and without validating it"() {
		given:
		stepExecution.status = BatchStatus.FAILED
		stepExecution.addFailureException(new IllegalStateException('outer', new IllegalArgumentException('inner')))

		when:
		StepReport stepReport = stepReportFactory.create(stepExecution)

		then:
		1 * stepToStepPropertiesProviderMock.provide() >> [(STEP_NAME): new StepProperties(order: 1)]
		0 * _
		stepReport.status() == 'FAILED'
		stepReport.failures() == ['java.lang.IllegalStateException: outer', 'java.lang.IllegalArgumentException: inner']
		stepReport.diff() == null
		stepReport.validation().outcome() == StepValidation.Outcome.NOT_RUN
		stepReport.stopsEtl()
	}

}
