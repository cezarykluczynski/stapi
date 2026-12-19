package com.cezarykluczynski.stapi.etl.genderize.store

import com.cezarykluczynski.stapi.etl.common.aws.S3ClientFactory
import com.cezarykluczynski.stapi.etl.genderize.dto.NameGenderDTO
import software.amazon.awssdk.core.ResponseBytes
import software.amazon.awssdk.core.exception.SdkClientException
import software.amazon.awssdk.core.sync.RequestBody
import software.amazon.awssdk.services.s3.S3Client
import software.amazon.awssdk.services.s3.model.GetObjectRequest
import software.amazon.awssdk.services.s3.model.GetObjectResponse
import software.amazon.awssdk.services.s3.model.NoSuchKeyException
import software.amazon.awssdk.services.s3.model.PutObjectRequest
import spock.lang.Specification
import tools.jackson.databind.json.JsonMapper

class S3GenderizeAnswersStoreTest extends Specification {

	private static final String BUCKET = 'BUCKET'
	private static final String KEY = 'genderize/answers.json'
	private static final NameGenderDTO ALI = new NameGenderDTO(name: 'Ali', gender: 'male', probability: 0.95f)
	private static final NameGenderDTO ZOE = new NameGenderDTO(name: 'Zoe', gender: 'female', probability: 1.0f)

	private GenderizeAnswersS3Properties genderizeAnswersS3Properties

	private S3ClientFactory s3ClientFactoryMock

	private S3Client s3ClientMock

	private S3GenderizeAnswersStore s3GenderizeAnswersStore

	void setup() {
		genderizeAnswersS3Properties = new GenderizeAnswersS3Properties(enabled: true, bucket: BUCKET, key: KEY, region: 'eu-central-1',
				profile: 'stapi-etl')
		s3ClientFactoryMock = Mock()
		s3ClientMock = Mock()
		s3GenderizeAnswersStore = new S3GenderizeAnswersStore(genderizeAnswersS3Properties, s3ClientFactoryMock, JsonMapper.builder().build())
	}

	void "requires bucket and key"() {
		given:
		genderizeAnswersS3Properties.bucket = bucket
		genderizeAnswersS3Properties.key = key

		when:
		s3GenderizeAnswersStore.afterPropertiesSet()

		then:
		0 * _
		thrown(IllegalStateException)

		where:
		bucket | key
		''     | KEY
		BUCKET | null
	}

	void "loads what was saved, sorted by name, then closes client"() {
		given:
		byte[] savedObject = null

		when: 'there are no saved answers yet'
		s3GenderizeAnswersStore.afterPropertiesSet()

		then:
		1 * s3ClientFactoryMock.create('saved genderize.io answers in S3', 'eu-central-1', 'stapi-etl') >> s3ClientMock
		1 * s3ClientMock.getObjectAsBytes(_ as GetObjectRequest) >> { throw NoSuchKeyException.builder().build() }
		0 * _
		s3GenderizeAnswersStore.answers == [:]

		when:
		s3GenderizeAnswersStore.save('Zoe', ZOE)
		s3GenderizeAnswersStore.save('Ali', ALI)

		then:
		2 * s3ClientMock.putObject(_ as PutObjectRequest, _ as RequestBody) >> { PutObjectRequest request, RequestBody requestBody ->
			assert request.bucket() == BUCKET
			assert request.key() == KEY
			savedObject = requestBody.contentStreamProvider().newStream().readAllBytes()
			null
		}
		0 * _
		new String(savedObject).indexOf('Ali') < new String(savedObject).indexOf('Zoe')

		when: 'next run starts'
		s3GenderizeAnswersStore = new S3GenderizeAnswersStore(genderizeAnswersS3Properties, s3ClientFactoryMock, JsonMapper.builder().build())
		s3GenderizeAnswersStore.afterPropertiesSet()

		then:
		1 * s3ClientFactoryMock.create(*_) >> s3ClientMock
		1 * s3ClientMock.getObjectAsBytes(_ as GetObjectRequest) >> { GetObjectRequest request ->
			assert request.bucket() == BUCKET
			assert request.key() == KEY
			ResponseBytes.fromByteArray(GetObjectResponse.builder().build(), savedObject)
		}
		0 * _
		s3GenderizeAnswersStore.answers == [Ali: ALI, Zoe: ZOE]

		when:
		s3GenderizeAnswersStore.destroy()

		then:
		1 * s3ClientMock.close()
		0 * _
	}

	void "does not replace saved answers when they could not be read"() {
		when:
		s3GenderizeAnswersStore.afterPropertiesSet()
		s3GenderizeAnswersStore.save('Ali', ALI)

		then:
		1 * s3ClientFactoryMock.create(*_) >> s3ClientMock
		1 * s3ClientMock.getObjectAsBytes(_ as GetObjectRequest) >> response
		0 * _

		where:
		response << [
				{ throw SdkClientException.create('network') },
				{ ResponseBytes.fromByteArray(GetObjectResponse.builder().build(), 'not json'.bytes) }
		]
	}

	void "saves all answers again after a failed save"() {
		given:
		s3ClientFactoryMock.create(*_) >> s3ClientMock
		int saves = 0
		String content = null

		when:
		s3GenderizeAnswersStore.afterPropertiesSet()
		s3GenderizeAnswersStore.save('Ali', ALI)
		s3GenderizeAnswersStore.save('Zoe', ZOE)

		then:
		1 * s3ClientMock.getObjectAsBytes(_ as GetObjectRequest) >> { throw NoSuchKeyException.builder().build() }
		2 * s3ClientMock.putObject(_ as PutObjectRequest, _ as RequestBody) >> { PutObjectRequest request, RequestBody requestBody ->
			saves++
			if (saves == 1) {
				throw SdkClientException.create('network')
			}
			content = new String(requestBody.contentStreamProvider().newStream().readAllBytes())
			null
		}
		content.contains('Ali')
		content.contains('Zoe')
	}

}
