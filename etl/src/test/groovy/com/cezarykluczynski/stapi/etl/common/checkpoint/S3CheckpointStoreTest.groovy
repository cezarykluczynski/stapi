package com.cezarykluczynski.stapi.etl.common.checkpoint

import software.amazon.awssdk.core.ResponseBytes
import software.amazon.awssdk.core.exception.SdkClientException
import software.amazon.awssdk.core.sync.RequestBody
import software.amazon.awssdk.core.sync.ResponseTransformer
import software.amazon.awssdk.services.s3.S3Client
import software.amazon.awssdk.services.s3.model.GetObjectRequest
import software.amazon.awssdk.services.s3.model.GetObjectResponse
import software.amazon.awssdk.services.s3.model.ListObjectsV2Request
import software.amazon.awssdk.services.s3.model.ListObjectsV2Response
import software.amazon.awssdk.services.s3.model.NoSuchKeyException
import software.amazon.awssdk.services.s3.model.PutObjectRequest
import software.amazon.awssdk.services.s3.model.PutObjectResponse
import software.amazon.awssdk.services.s3.model.S3Object
import spock.lang.Specification

import java.nio.file.Path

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

	void "finds the checkpoint with the highest step number of the run, across pages, ignoring other files"() {
		given:
		checkpointS3Properties.prefix = 'checkpoints'
		String runPrefix = 'checkpoints/2026-12/'

		List<ListObjectsV2Request> requests = []
		ListObjectsV2Response firstPage = ListObjectsV2Response.builder()
				.contents(s3Object(runPrefix + 'step_02_CREATE_SERIES.sql'), s3Object(runPrefix + 'step_10_CREATE_TITLES.sql'))
				.isTruncated(true)
				.nextContinuationToken('TOKEN')
				.build()
		ListObjectsV2Response secondPage = ListObjectsV2Response.builder()
				.contents(s3Object(runPrefix + 'step_09_CREATE_ORGANIZATIONS.sql'), s3Object(runPrefix + 'step_99_CREATE_X.backup'),
						s3Object(runPrefix + 'step_11_CREATE_OCCUPATIONS.json'), s3Object(runPrefix + 'older/step_50_CREATE_Y.sql'))
				.isTruncated(false)
				.build()

		when:
		Optional<String> latestKey = s3CheckpointStore.findLatestKey()

		then:
		2 * s3ClientMock.listObjectsV2(_ as ListObjectsV2Request) >> { ListObjectsV2Request request ->
			requests << request
			requests.size() == 1 ? firstPage : secondPage
		}
		0 * _
		latestKey.get() == runPrefix + 'step_10_CREATE_TITLES.sql'
		requests*.bucket() == [BUCKET, BUCKET]
		requests*.prefix() == [runPrefix, runPrefix]
		requests*.continuationToken() == [null, 'TOKEN']
	}

	void "uploads report next to the checkpoint"() {
		when:
		boolean result = s3CheckpointStore.uploadReport('{}'.bytes, 3, 'CREATE_SEASONS')

		then:
		1 * s3ClientMock.putObject(_ as PutObjectRequest, _ as RequestBody) >> { PutObjectRequest request, RequestBody requestBody ->
			assert request.bucket() == BUCKET
			assert request.key() == '2026-12/step_03_CREATE_SEASONS.json'
			assert request.contentType() == 'application/json'
			PutObjectResponse.builder().build()
		}
		0 * _
		result
	}

	void "returns false when report upload fails"() {
		when:
		boolean result = s3CheckpointStore.uploadReport('{}'.bytes, 3, 'CREATE_SEASONS')

		then:
		1 * s3ClientMock.putObject(_ as PutObjectRequest, _ as RequestBody) >> { throw SdkClientException.create('network') }
		0 * _
		!result
	}

	void "uploads any file of the run"() {
		when:
		s3CheckpointStore.uploadFile('release/STAFF.json.gz', 'content'.bytes)

		then:
		1 * s3ClientMock.putObject(_ as PutObjectRequest, _ as RequestBody) >> { PutObjectRequest putObjectRequest, RequestBody requestBody ->
			assert putObjectRequest.key() == '2026-12/release/STAFF.json.gz'
			assert requestBody.contentStreamProvider().newStream().text == 'content'
			PutObjectResponse.builder().build()
		}
		0 * _
	}

	void "downloads file of any run, if it exists"() {
		when:
		Optional<byte[]> existing = s3CheckpointStore.downloadFile('2026-11', 'file.json')
		Optional<byte[]> missing = s3CheckpointStore.downloadFile('2026-10', 'file.json')

		then:
		1 * s3ClientMock.getObjectAsBytes({ GetObjectRequest request -> request.key() == '2026-11/file.json' } as GetObjectRequest) >>
				ResponseBytes.fromByteArray(GetObjectResponse.builder().build(), 'content'.bytes)
		1 * s3ClientMock.getObjectAsBytes({ GetObjectRequest request -> request.key() == '2026-10/file.json' } as GetObjectRequest) >> {
			throw NoSuchKeyException.builder().build()
		}
		0 * _
		new String(existing.get()) == 'content'
		missing.empty
	}

	void "finds no checkpoint when the run has none"() {
		when:
		Optional<String> latestKey = s3CheckpointStore.findLatestKey()

		then:
		1 * s3ClientMock.listObjectsV2(_ as ListObjectsV2Request) >> { ListObjectsV2Request request ->
			assert request.prefix() == '2026-12/'
			ListObjectsV2Response.builder()
					.isTruncated(false)
					.build()
		}
		0 * _
		latestKey.empty
	}

	void "downloads checkpoint to file"() {
		given:
		Path targetFile = Path.of('target.sql')

		when:
		s3CheckpointStore.download('2026-12/step_03_CREATE_SEASONS.sql', targetFile)

		then:
		1 * s3ClientMock.getObject(_ as GetObjectRequest, _ as ResponseTransformer) >> { GetObjectRequest request, ResponseTransformer transformer ->
			assert request.bucket() == BUCKET
			assert request.key() == '2026-12/step_03_CREATE_SEASONS.sql'
			null
		}
		0 * _
	}

	private static S3Object s3Object(String key) {
		S3Object.builder().key(key).build()
	}

}
