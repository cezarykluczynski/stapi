package com.cezarykluczynski.stapi.etl.common.service.step.report

import com.cezarykluczynski.stapi.etl.common.checkpoint.S3CheckpointStore
import com.cezarykluczynski.stapi.etl.configuration.job.success.StepSuccessParameters
import com.cezarykluczynski.stapi.etl.configuration.job.success.StepValidation
import org.springframework.batch.core.step.StepExecution
import org.springframework.beans.factory.ObjectProvider
import spock.lang.Specification
import spock.lang.TempDir
import tools.jackson.databind.JsonNode
import tools.jackson.databind.ObjectMapper
import tools.jackson.databind.json.JsonMapper

import java.nio.file.Files
import java.nio.file.Path
import java.time.Instant

class StepReportLoggerTest extends Specification {

	static final String STEP_NAME = 'CREATE_COMPANIES'
	static final StepReport STEP_REPORT = new StepReport(1, STEP_NAME, 1, 'COMPLETED', Instant.parse('2026-12-17T17:32:14Z'),
			Instant.parse('2026-12-17T17:41:21Z'), 849, 807, [], new StepReport.Diff('https://stapi.co/', 700, 807, ['Trek'], ['YouTube']),
			new StepValidation(StepValidation.Outcome.FAILED, true, false, StepSuccessParameters.builder().maxEntriesRemoved(2).build()), false,
			[PARSE_REQUEST: 331L], 461000)

	@TempDir
	Path directory

	ObjectMapper objectMapper
	StepReportProperties stepReportProperties
	StepReportFactory stepReportFactoryMock
	ObjectProvider<S3CheckpointStore> s3CheckpointStoreProviderMock
	S3CheckpointStore s3CheckpointStoreMock
	StepReportLogger stepReportLogger
	StepExecution stepExecution

	void setup() {
		objectMapper = JsonMapper.builder().build()
		stepReportProperties = new StepReportProperties(enabled: true)
		stepReportFactoryMock = Mock()
		s3CheckpointStoreProviderMock = Mock()
		s3CheckpointStoreMock = Mock()
		stepReportLogger = new StepReportLogger(stepReportProperties, stepReportFactoryMock, objectMapper, s3CheckpointStoreProviderMock)
		stepExecution = new StepExecution(STEP_NAME, null)
	}

	void "does nothing when disabled, or when step starts"() {
		given:
		stepReportProperties.enabled = false

		when:
		stepReportLogger.afterPropertiesSet()
		stepReportLogger.stepStarted(stepExecution)
		stepReportLogger.stepEnded(stepExecution)

		then:
		0 * _
	}

	void "requires a directory or checkpoints in S3"() {
		when:
		stepReportLogger.afterPropertiesSet()

		then:
		1 * s3CheckpointStoreProviderMock.ifAvailable >> null
		0 * _
		thrown(IllegalStateException)

		when:
		stepReportLogger.afterPropertiesSet()

		then:
		1 * s3CheckpointStoreProviderMock.ifAvailable >> s3CheckpointStoreMock
		0 * _
		notThrown(IllegalStateException)
	}

	void "writes report to a directory, creating it when needed"() {
		given:
		stepReportProperties.directory = directory.resolve('reports').toString()

		when:
		stepReportLogger.stepEnded(stepExecution)

		then:
		1 * stepReportFactoryMock.create(stepExecution) >> STEP_REPORT
		1 * s3CheckpointStoreProviderMock.ifAvailable >> null
		0 * _
		JsonNode json = objectMapper.readTree(Files.readString(directory.resolve('reports').resolve('step_01_CREATE_COMPANIES.json')))
		json.get('formatVersion').asInt() == 1
		json.get('stepName').asString() == STEP_NAME
		json.get('startedAt').asString() == '2026-12-17T17:32:14Z'
		json.get('diff').get('addedNames').get(0).asString() == 'YouTube'
		json.get('validation').get('outcome').asString() == 'FAILED'
		json.get('validation').get('limits').get('maxEntriesRemoved').asInt() == 2
		!json.get('stopsEtl').asBoolean()
		json.get('pageFetches').get('PARSE_REQUEST').asLong() == 331
	}

	void "uploads report when checkpoints go to S3"() {
		when:
		stepReportLogger.stepEnded(stepExecution)

		then:
		1 * stepReportFactoryMock.create(stepExecution) >> STEP_REPORT
		1 * s3CheckpointStoreProviderMock.ifAvailable >> s3CheckpointStoreMock
		1 * s3CheckpointStoreMock.uploadReport(_ as byte[], 1, STEP_NAME) >> { byte[] content, Integer stepOrder, String stepName ->
			assert objectMapper.readTree(content).get('stepName').asString() == STEP_NAME
			true
		}
		0 * _
	}

	void "does not throw when report cannot be written"() {
		given:
		Path file = Files.createFile(directory.resolve('file'))
		stepReportProperties.directory = file.toString()

		when:
		stepReportLogger.stepEnded(stepExecution)

		then:
		1 * stepReportFactoryMock.create(stepExecution) >> STEP_REPORT
		1 * s3CheckpointStoreProviderMock.ifAvailable >> null
		0 * _
		notThrown(Exception)
	}

}
