package com.cezarykluczynski.stapi.etl.genderize.store

import com.cezarykluczynski.stapi.etl.common.checkpoint.CheckpointProperties
import com.cezarykluczynski.stapi.etl.common.checkpoint.S3CheckpointStore
import com.cezarykluczynski.stapi.etl.genderize.dto.NameGenderDTO
import software.amazon.awssdk.core.exception.SdkClientException
import spock.lang.Specification
import tools.jackson.databind.json.JsonMapper

class RunGenderizeAnswersStoreTest extends Specification {

	private static final String RUN_ID = '2027-01'
	private static final String FILE_NAME = 'genderize-answers.json'
	private static final NameGenderDTO ROBIN = new NameGenderDTO(name: 'Robin', gender: 'male', probability: 0.92f)
	private static final NameGenderDTO KIM = new NameGenderDTO(name: 'Kim', gender: 'female', probability: 0.91f)

	private S3CheckpointStore s3CheckpointStoreMock

	private RunGenderizeAnswersStore runGenderizeAnswersStore

	void setup() {
		s3CheckpointStoreMock = Mock()
		runGenderizeAnswersStore = create()
	}

	void "loads what was saved earlier in the run"() {
		given:
		byte[] saved = null

		when:
		runGenderizeAnswersStore.afterPropertiesSet()
		runGenderizeAnswersStore.save('Robin', ROBIN)
		runGenderizeAnswersStore.save('Kim', KIM)

		then:
		1 * s3CheckpointStoreMock.downloadFile(RUN_ID, FILE_NAME) >> Optional.empty()
		2 * s3CheckpointStoreMock.uploadFile(FILE_NAME, _ as byte[]) >> { String name, byte[] content -> saved = content }
		0 * _

		when: 'the run is resumed'
		runGenderizeAnswersStore = create()
		runGenderizeAnswersStore.afterPropertiesSet()

		then:
		1 * s3CheckpointStoreMock.downloadFile(RUN_ID, FILE_NAME) >> Optional.of(saved)
		0 * _
		runGenderizeAnswersStore.answers == [Kim: KIM, Robin: ROBIN]
	}

	void "does not replace saved answers when they could not be read"() {
		when:
		runGenderizeAnswersStore.afterPropertiesSet()
		runGenderizeAnswersStore.save('Robin', ROBIN)

		then:
		1 * s3CheckpointStoreMock.downloadFile(RUN_ID, FILE_NAME) >> { throw SdkClientException.create('network') }
		0 * _
	}

	void "goes on when an answer could not be saved"() {
		when:
		runGenderizeAnswersStore.afterPropertiesSet()
		runGenderizeAnswersStore.save('Robin', ROBIN)

		then:
		1 * s3CheckpointStoreMock.downloadFile(RUN_ID, FILE_NAME) >> Optional.empty()
		1 * s3CheckpointStoreMock.uploadFile(FILE_NAME, _ as byte[]) >> { throw SdkClientException.create('network') }
		0 * _
		runGenderizeAnswersStore.answers == [Robin: ROBIN]
	}

	private RunGenderizeAnswersStore create() {
		new RunGenderizeAnswersStore(s3CheckpointStoreMock, new CheckpointProperties(runId: RUN_ID), JsonMapper.builder().build())
	}

}
