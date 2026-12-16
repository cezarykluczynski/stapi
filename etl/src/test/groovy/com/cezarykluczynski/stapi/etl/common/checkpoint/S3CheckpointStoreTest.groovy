package com.cezarykluczynski.stapi.etl.common.checkpoint

import software.amazon.awssdk.core.exception.SdkClientException
import software.amazon.awssdk.core.sync.RequestBody
import software.amazon.awssdk.services.s3.S3Client
import software.amazon.awssdk.services.s3.model.PutObjectRequest
import software.amazon.awssdk.services.s3.model.PutObjectResponse
import spock.lang.Specification

class S3CheckpointStoreTest extends Specification {

	static final String BUCKET = 'BUCKET'
	static final String RUN_ID = '2026-12'
	static final String STEP_NAME = 'CREATE_COMPANIES'

	S3Client s3ClientMock
	CheckpointProperties checkpointProperties
	CheckpointS3Properties checkpointS3Properties
	S3CheckpointStore s3CheckpointStore
	File backupFile

	void setup() {
		s3ClientMock = Mock()
		checkpointProperties = new CheckpointProperties(runId: RUN_ID)
		checkpointS3Properties = new CheckpointS3Properties(enabled: true, bucket: BUCKET)
		s3CheckpointStore = new S3CheckpointStore(s3ClientMock, checkpointProperties, checkpointS3Properties)
		backupFile = File.createTempFile('stapi', '.sql')
	}

	void cleanup() {
		backupFile.delete()
	}

	void "uploads backup file under prefix, run id and step"() {
		given:
		checkpointS3Properties.prefix = prefix

		when:
		boolean result = s3CheckpointStore.upload(backupFile, 1, STEP_NAME)

		then:
		1 * s3ClientMock.putObject(_ as PutObjectRequest, _ as RequestBody) >> { PutObjectRequest putObjectRequest, RequestBody requestBody ->
			assert putObjectRequest.bucket() == BUCKET
			assert putObjectRequest.key() == key
			PutObjectResponse.builder().build()
		}
		0 * _
		result

		where:
		prefix             | key
		null               | '2026-12/step_01_CREATE_COMPANIES.sql'
		''                 | '2026-12/step_01_CREATE_COMPANIES.sql'
		'checkpoints'      | 'checkpoints/2026-12/step_01_CREATE_COMPANIES.sql'
		'/etl/checkpoints/' | 'etl/checkpoints/2026-12/step_01_CREATE_COMPANIES.sql'
	}

	void "returns false when upload fails"() {
		when:
		boolean result = s3CheckpointStore.upload(backupFile, 12, STEP_NAME)

		then:
		1 * s3ClientMock.putObject(_ as PutObjectRequest, _ as RequestBody) >> {
			throw SdkClientException.create('Unable to load credentials')
		}
		0 * _
		!result
	}

}
