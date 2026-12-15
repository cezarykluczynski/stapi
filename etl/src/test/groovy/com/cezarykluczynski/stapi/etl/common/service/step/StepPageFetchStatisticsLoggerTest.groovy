package com.cezarykluczynski.stapi.etl.common.service.step

import com.cezarykluczynski.stapi.etl.mediawiki.statistics.PageFetchEvent
import com.cezarykluczynski.stapi.etl.mediawiki.statistics.PageFetchStatistics
import org.springframework.batch.core.step.StepExecution
import spock.lang.Specification

import java.time.LocalDateTime

class StepPageFetchStatisticsLoggerTest extends Specification {

	private static final String STEP_NAME = 'createCharacters'

	private PageFetchStatistics pageFetchStatisticsMock

	private StepPageFetchStatisticsLogger stepPageFetchStatisticsLogger

	void setup() {
		pageFetchStatisticsMock = Mock()
		stepPageFetchStatisticsLogger = new StepPageFetchStatisticsLogger(pageFetchStatisticsMock)
	}

	void "resets statistics when step starts"() {
		when:
		stepPageFetchStatisticsLogger.stepStarted(Mock(StepExecution))

		then:
		1 * pageFetchStatisticsMock.reset()
		0 * _
	}

	void "reads every statistic when step ends"() {
		given:
		StepExecution stepExecution = Mock()
		LocalDateTime startTime = LocalDateTime.of(2026, 12, 15, 10, 0)

		when:
		stepPageFetchStatisticsLogger.stepEnded(stepExecution)

		then:
		PageFetchEvent.values().each { PageFetchEvent pageFetchEvent ->
			1 * pageFetchStatisticsMock.get(pageFetchEvent) >> 10
		}
		1 * pageFetchStatisticsMock.wikiMillis >> 30000
		_ * stepExecution.startTime >> startTime
		_ * stepExecution.lastUpdated >> startTime.plusMinutes(1)
		1 * stepExecution.stepName >> STEP_NAME
		0 * _
	}

	void "tolerates a step without start time"() {
		given:
		StepExecution stepExecution = Mock()

		when:
		stepPageFetchStatisticsLogger.stepEnded(stepExecution)

		then:
		_ * pageFetchStatisticsMock.get(_) >> 0
		1 * pageFetchStatisticsMock.wikiMillis >> 0
		_ * stepExecution.startTime >> null
		1 * stepExecution.stepName >> STEP_NAME
		0 * _
		notThrown(Exception)
	}

}
