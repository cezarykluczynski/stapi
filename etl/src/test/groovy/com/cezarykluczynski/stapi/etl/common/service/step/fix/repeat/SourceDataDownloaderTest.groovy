package com.cezarykluczynski.stapi.etl.common.service.step.fix.repeat

import com.cezarykluczynski.stapi.etl.common.aws.S3ClientFactory
import com.cezarykluczynski.stapi.etl.common.service.step.check.StepCheckStore
import com.cezarykluczynski.stapi.etl.genderize.store.GenderizeAnswersS3Properties
import com.cezarykluczynski.stapi.etl.mediawiki.cache.persistent.PersistentPageCacheS3Properties
import software.amazon.awssdk.core.ResponseBytes
import software.amazon.awssdk.core.exception.SdkClientException
import software.amazon.awssdk.services.s3.S3Client
import software.amazon.awssdk.services.s3.model.GetObjectRequest
import software.amazon.awssdk.services.s3.model.GetObjectResponse
import software.amazon.awssdk.services.s3.model.ListObjectsV2Request
import software.amazon.awssdk.services.s3.model.ListObjectsV2Response
import software.amazon.awssdk.services.s3.model.NoSuchKeyException
import software.amazon.awssdk.services.s3.model.S3Object
import spock.lang.Specification
import spock.lang.TempDir
import tools.jackson.databind.json.JsonMapper

import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.CompletionException

class SourceDataDownloaderTest extends Specification {

	static final String BUCKET = 'BUCKET'
	static final String ANSWERS_KEY = 'genderize/answers.json'
	static final String PAGE = 'memory_alpha_en/pages/ab/abc.xml.gz'
	static final String MANIFEST = 'memory_alpha_en/manifest.tsv.gz'

	@TempDir
	Path directory

	S3ClientFactory s3ClientFactoryMock = Mock()
	S3Client s3ClientMock = Mock()
	StepCheckStore stepCheckStoreMock = Mock()
	SourceDataDownloader sourceDataDownloader = new SourceDataDownloader(
			new PersistentPageCacheS3Properties(bucket: BUCKET, prefix: '/page-cache', region: 'eu-central-1', profile: 'profile'),
			new GenderizeAnswersS3Properties(bucket: BUCKET, key: ANSWERS_KEY), s3ClientFactoryMock, stepCheckStoreMock, JsonMapper.builder().build())

	void "downloads all pages, and answers of the run and of all runs"() {
		when:
		sourceDataDownloader.download(directory)

		then:
		1 * s3ClientFactoryMock.create('source data in S3', 'eu-central-1', 'profile') >> s3ClientMock
		2 * s3ClientMock.listObjectsV2(_ as ListObjectsV2Request) >> { ListObjectsV2Request request ->
			assert request.bucket() == BUCKET
			assert request.prefix() == 'page-cache/'
			request.continuationToken() == null ? createPage(['page-cache/', "page-cache/$PAGE"], 'next') : createPage(["page-cache/$MANIFEST"], null)
		}
		2 * s3ClientMock.getObject(_ as GetObjectRequest, _ as Path) >> { GetObjectRequest request, Path file ->
			Files.writeString(file, request.key())
			null
		}
		1 * stepCheckStoreMock.find('genderize-answers.json') >> Optional.of(createAnswers(Robin: 0.92, Jean: 0.93))
		1 * s3ClientMock.getObjectAsBytes(createRequest(ANSWERS_KEY)) >> createBytes(createAnswers(Jean: 0.96, Nichelle: 1))
		1 * s3ClientMock.close()
		0 * _
		Files.readString(directory.resolve('pages').resolve(PAGE)) == "page-cache/$PAGE"
		Files.readString(directory.resolve('pages').resolve(MANIFEST)) == "page-cache/$MANIFEST"
		Map answers = JsonMapper.builder().build().readValue(directory.resolve('genderize-answers.json').toFile(), Map)
		answers.collectEntries { [it.key, it.value.probability] } == [Jean: 0.96, Nichelle: 1.0, Robin: 0.92]
	}

	void "needs no answers"() {
		when:
		sourceDataDownloader.download(directory)

		then:
		1 * s3ClientFactoryMock.create(*_) >> s3ClientMock
		1 * s3ClientMock.listObjectsV2(_ as ListObjectsV2Request) >> createPage([], null)
		1 * stepCheckStoreMock.find('genderize-answers.json') >> Optional.empty()
		1 * s3ClientMock.getObjectAsBytes(createRequest(ANSWERS_KEY)) >> { throw NoSuchKeyException.builder().build() }
		1 * s3ClientMock.close()
		0 * _
		Files.readString(directory.resolve('genderize-answers.json')) == '{}'
	}

	void "stops when a page is missing"() {
		when:
		sourceDataDownloader.download(directory)

		then:
		1 * s3ClientFactoryMock.create(*_) >> s3ClientMock
		1 * s3ClientMock.listObjectsV2(_ as ListObjectsV2Request) >> createPage(["page-cache/$PAGE"], null)
		1 * s3ClientMock.getObject(_ as GetObjectRequest, _ as Path) >> { throw SdkClientException.create('network') }
		1 * s3ClientMock.close()
		0 * _
		CompletionException e = thrown()
		e.cause.message.contains('network')
	}

	private static ListObjectsV2Response createPage(List<String> keys, String nextToken) {
		ListObjectsV2Response.builder()
				.contents(keys.collect { S3Object.builder().key(it).build() })
				.isTruncated(nextToken != null)
				.nextContinuationToken(nextToken)
				.build()
	}

	private static byte[] createAnswers(Map<String, BigDecimal> probabilities) {
		JsonMapper.builder().build().writeValueAsBytes(probabilities.collectEntries { [it.key, [name: it.key, gender: 'female', probability: it.value]] })
	}

	private static GetObjectRequest createRequest(String key) {
		GetObjectRequest.builder().bucket(BUCKET).key(key).build()
	}

	private static ResponseBytes<GetObjectResponse> createBytes(byte[] content) {
		ResponseBytes.fromByteArray(GetObjectResponse.builder().build(), content)
	}

}
