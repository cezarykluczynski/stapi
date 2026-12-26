package com.cezarykluczynski.stapi.etl.common.service.step.check

import com.cezarykluczynski.stapi.etl.common.checkpoint.CheckpointProperties
import com.cezarykluczynski.stapi.etl.common.checkpoint.S3CheckpointStore
import org.springframework.beans.factory.ObjectProvider
import spock.lang.Specification
import spock.lang.TempDir

import java.nio.file.Files
import java.nio.file.Path

class StepCheckStoreTest extends Specification {

	static final String NAME = 'release/2026-12/COMPANY.json.gz'
	static final byte[] CONTENT = [1, 2, 3]

	@TempDir
	Path directory

	StepCheckProperties stepCheckProperties
	CheckpointProperties checkpointProperties
	S3CheckpointStore s3CheckpointStoreMock
	ObjectProvider<S3CheckpointStore> s3CheckpointStoreProviderMock
	StepCheckStore stepCheckStore

	void setup() {
		stepCheckProperties = new StepCheckProperties(previousRunId: '2026-12', directory: directory.toString())
		checkpointProperties = new CheckpointProperties(runId: '2027-01')
		s3CheckpointStoreMock = Mock()
		s3CheckpointStoreProviderMock = Mock()
		stepCheckStore = new StepCheckStore(stepCheckProperties, checkpointProperties, s3CheckpointStoreProviderMock)
	}

	void "uses S3 when it is enabled"() {
		when:
		stepCheckStore.save(NAME, CONTENT)
		Optional<byte[]> current = stepCheckStore.find(NAME)
		Optional<byte[]> previous = stepCheckStore.findInPreviousRun(NAME)

		then:
		3 * s3CheckpointStoreProviderMock.ifAvailable >> s3CheckpointStoreMock
		1 * s3CheckpointStoreMock.uploadFile(NAME, CONTENT)
		1 * s3CheckpointStoreMock.downloadFile('2027-01', NAME) >> Optional.of(CONTENT)
		1 * s3CheckpointStoreMock.downloadFile('2026-12', NAME) >> Optional.empty()
		0 * _
		current.get() == CONTENT
		previous.empty
	}

	void "uses directory without S3"() {
		when:
		stepCheckStore.save(NAME, CONTENT)

		then:
		stepCheckStore.find(NAME).get() == CONTENT
		stepCheckStore.findInPreviousRun(NAME).empty
		Files.readAllBytes(directory.resolve('2027-01').resolve(NAME)) == CONTENT

		when:
		checkpointProperties.runId = '2026-12'
		stepCheckStore.save(NAME, CONTENT)

		then:
		stepCheckStore.findInPreviousRun(NAME).get() == CONTENT
	}

	void "finds nothing in previous run when it is not known"() {
		given:
		stepCheckProperties.previousRunId = ''

		when:
		Optional<byte[]> previous = stepCheckStore.findInPreviousRun(NAME)

		then:
		0 * _
		previous.empty
	}

	void "needs a place for files"() {
		given:
		stepCheckProperties.directory = null

		when:
		stepCheckStore.find(NAME)

		then:
		thrown(IllegalStateException)
	}

}
