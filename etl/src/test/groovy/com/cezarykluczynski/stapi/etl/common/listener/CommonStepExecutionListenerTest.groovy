package com.cezarykluczynski.stapi.etl.common.listener

import com.cezarykluczynski.stapi.etl.common.service.step.ChunkLogger
import com.cezarykluczynski.stapi.etl.common.service.step.StepLogger
import org.springframework.batch.core.scope.context.ChunkContext
import org.springframework.batch.core.step.StepExecution
import org.springframework.batch.core.listener.CompositeStepExecutionListener
import org.springframework.batch.core.listener.StepExecutionListener
import spock.lang.Specification

class CommonStepExecutionListenerTest extends Specification {

	private StepLogger stepLogger1

	private StepLogger stepLogger2

	private ChunkLogger chunkLogger1

	private ChunkLogger chunkLogger2

	private List<StepLogger> stepLoggerList

	private List<ChunkLogger> chunkLoggerList

	private StepExecution stepExecutionMock

	private ChunkContext chunkContextMock

	private CommonStepExecutionListener commonStepExecutionListener

	void setup() {
		stepLogger1 = Mock()
		stepLogger2 = Mock()
		chunkLogger1 = Mock()
		chunkLogger2 = Mock()
		stepLoggerList = [stepLogger1, stepLogger2]
		chunkLoggerList = [chunkLogger1, chunkLogger2]
		stepExecutionMock = Mock()
		chunkContextMock = Mock()
		commonStepExecutionListener = new CommonStepExecutionListener(stepLoggerList, chunkLoggerList)
	}

	void "logs before step"() {
		when: 'before step callback is called'
		commonStepExecutionListener.beforeStep(stepExecutionMock)

		then: 'first logger is interacted with'
		1 * stepLogger1.stepStarted(stepExecutionMock)

		then: 'second logger is interacted with'
		1 * stepLogger2.stepStarted(stepExecutionMock)

		then: 'no other interactions are expected'
		0 * _
	}

	void "logs and does a backup after step"() {
		when: 'after step callback is called'
		commonStepExecutionListener.afterStep(stepExecutionMock)

		then: 'first logger is interacted with'
		1 * stepLogger1.stepEnded(stepExecutionMock)

		then: 'second logger is interacted with'
		1 * stepLogger2.stepEnded(stepExecutionMock)

		then: 'no other interactions are expected'
		0 * _
	}

	void "keeps calling the other step loggers when one fails"() {
		when: 'after step callback is called'
		commonStepExecutionListener.afterStep(stepExecutionMock)

		then: 'first logger fails'
		1 * stepLogger1.stepEnded(stepExecutionMock) >> { throw new IllegalStateException('logger failed') }
		1 * stepExecutionMock.stepName >> 'CREATE_COMPANIES'

		then: 'second logger is still interacted with'
		1 * stepLogger2.stepEnded(stepExecutionMock)

		then: 'no other interactions are expected'
		0 * _
		notThrown(Exception)
	}

	void "logs after chunk"() {
		when: 'after chunk callback is called'
		commonStepExecutionListener.afterChunk(chunkContextMock)

		then: 'first logger is interacted with'
		1 * chunkLogger1.afterChunk(chunkContextMock)

		then: 'second logger is interacted with'
		1 * chunkLogger2.afterChunk(chunkContextMock)

		then: 'no other interactions are expected'
		0 * _
	}

	void "is called after other listeners when step ends"() {
		given:
		StepExecution stepExecution = Mock()
		StepLogger stepLogger = Mock()
		StepExecutionListener otherListener = Mock()
		CompositeStepExecutionListener compositeStepExecutionListener = new CompositeStepExecutionListener()
		compositeStepExecutionListener.register(otherListener)
		compositeStepExecutionListener.register(new CommonStepExecutionListener([stepLogger], []))

		when:
		compositeStepExecutionListener.afterStep(stepExecution)

		then:
		1 * otherListener.afterStep(stepExecution)

		then:
		1 * stepLogger.stepEnded(stepExecution)
	}

}
