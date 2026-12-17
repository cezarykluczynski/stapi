package com.cezarykluczynski.stapi.etl.mediawiki.cache.persistent

import com.cezarykluczynski.stapi.etl.common.aws.S3ClientFactory
import com.cezarykluczynski.stapi.etl.mediawiki.api.enums.MediaWikiSource
import com.cezarykluczynski.stapi.etl.mediawiki.statistics.PageFetchEvent
import com.cezarykluczynski.stapi.etl.mediawiki.statistics.PageFetchStatistics
import com.cezarykluczynski.stapi.util.exception.StapiRuntimeException
import software.amazon.awssdk.core.ResponseBytes
import software.amazon.awssdk.core.exception.SdkClientException
import software.amazon.awssdk.core.sync.RequestBody
import software.amazon.awssdk.services.s3.S3Client
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest
import software.amazon.awssdk.services.s3.model.GetObjectRequest
import software.amazon.awssdk.services.s3.model.GetObjectResponse
import software.amazon.awssdk.services.s3.model.ListObjectsV2Request
import software.amazon.awssdk.services.s3.model.NoSuchKeyException
import software.amazon.awssdk.services.s3.model.PutObjectRequest
import spock.lang.Specification

import java.nio.charset.StandardCharsets
import java.time.Instant
import java.util.zip.GZIPInputStream

class S3PersistentPageCacheStoreTest extends Specification {

	private static final MediaWikiSource MEDIA_WIKI_SOURCE = MediaWikiSource.MEMORY_ALPHA_EN
	private static final String BUCKET = 'BUCKET'
	private static final String TITLE = 'Spock'
	private static final String PAGE_BODY = '<api><parse title="Spock" pageid="1"></parse></api>'
	private static final String MANIFEST_KEY = 'page-cache/memory_alpha_en/manifest.tsv.gz'
	private static final String PAGE_KEY = 'page-cache/' + PersistentPageCacheLayout.pagePath(MEDIA_WIKI_SOURCE, TITLE)

	private S3ClientFactory s3ClientFactoryMock

	private S3Client s3ClientMock

	private PersistentPageCacheProperties persistentPageCacheProperties

	private PersistentPageCacheS3Properties persistentPageCacheS3Properties

	private PageFetchStatistics pageFetchStatistics

	private S3PersistentPageCacheStore s3PersistentPageCacheStore

	void setup() {
		s3ClientFactoryMock = Mock()
		s3ClientMock = Mock()
		persistentPageCacheProperties = new PersistentPageCacheProperties(enabled: true, store: PersistentPageCacheProperties.STORE_S3)
		persistentPageCacheS3Properties = new PersistentPageCacheS3Properties(bucket: BUCKET, prefix: '/page-cache/', region: 'eu-central-1',
				profile: 'stapi-admin')
		pageFetchStatistics = new PageFetchStatistics()
		s3PersistentPageCacheStore = new S3PersistentPageCacheStore(persistentPageCacheProperties, persistentPageCacheS3Properties,
				s3ClientFactoryMock, pageFetchStatistics)
	}

	void "creates S3 client and checks access on start, and closes it on stop"() {
		when:
		s3PersistentPageCacheStore.afterPropertiesSet()

		then:
		1 * s3ClientFactoryMock.create('persistent page cache in S3', 'eu-central-1', 'stapi-admin') >> s3ClientMock

		then:
		1 * s3ClientMock.listObjectsV2(_ as ListObjectsV2Request) >> { ListObjectsV2Request request ->
			assert request.bucket() == BUCKET
			assert request.prefix() == 'page-cache/'
			assert request.maxKeys() == 1
			null
		}
		0 * _

		when:
		s3PersistentPageCacheStore.destroy()

		then:
		1 * s3ClientMock.close()
		0 * _
	}

	void "fails on start when S3 cannot be accessed"() {
		when:
		s3PersistentPageCacheStore.afterPropertiesSet()

		then:
		1 * s3ClientFactoryMock.create(*_) >> s3ClientMock
		1 * s3ClientMock.listObjectsV2(_ as ListObjectsV2Request) >> { throw SdkClientException.create('session has expired') }
		0 * _
		IllegalStateException exception = thrown(IllegalStateException)
		exception.message.contains('aws sso login')
		exception.cause.message.contains('session has expired')
	}

	void "does not use S3 when the cache is disabled"() {
		given:
		persistentPageCacheProperties.enabled = false

		when:
		s3PersistentPageCacheStore.afterPropertiesSet()
		s3PersistentPageCacheStore.destroy()

		then:
		0 * _
	}

	void "requires a bucket"() {
		given:
		persistentPageCacheS3Properties.bucket = ''

		when:
		s3PersistentPageCacheStore.afterPropertiesSet()

		then:
		0 * _
		thrown(IllegalStateException)
	}

	void "saves page compressed, then loads it"() {
		given:
		start()
		byte[] storedObject = null

		when:
		s3PersistentPageCacheStore.savePage(MEDIA_WIKI_SOURCE, TITLE, PAGE_BODY)

		then:
		1 * s3ClientMock.putObject(_ as PutObjectRequest, _ as RequestBody) >> { PutObjectRequest request, RequestBody requestBody ->
			assert request.bucket() == BUCKET
			assert request.key() == PAGE_KEY
			storedObject = requestBody.contentStreamProvider().newStream().readAllBytes()
			null
		}
		0 * _
		gunzip(storedObject) == PAGE_BODY

		when:
		String pageBody = s3PersistentPageCacheStore.loadPage(MEDIA_WIKI_SOURCE, TITLE)

		then:
		1 * s3ClientMock.getObjectAsBytes(_ as GetObjectRequest) >> { GetObjectRequest request ->
			assert request.bucket() == BUCKET
			assert request.key() == PAGE_KEY
			ResponseBytes.fromByteArray(GetObjectResponse.builder().build(), storedObject)
		}
		0 * _
		pageBody == PAGE_BODY
		pageFetchStatistics.get(PageFetchEvent.PERSISTENT_STORE_READ_HIT) == 1L
	}

	void "treats missing page as a miss"() {
		given:
		start()

		when:
		String pageBody = s3PersistentPageCacheStore.loadPage(MEDIA_WIKI_SOURCE, TITLE)

		then:
		1 * s3ClientMock.getObjectAsBytes(_ as GetObjectRequest) >> { throw NoSuchKeyException.builder().build() }
		0 * _
		pageBody == null
		pageFetchStatistics.get(PageFetchEvent.PERSISTENT_STORE_READ_MISS) == 1L
	}

	void "throws exception when existing manifest cannot be read, so that it is not replaced"() {
		given:
		start()

		when:
		s3PersistentPageCacheStore.loadManifest(MEDIA_WIKI_SOURCE)

		then:
		1 * s3ClientMock.getObjectAsBytes(_ as GetObjectRequest) >> response
		0 * _
		StapiRuntimeException exception = thrown(StapiRuntimeException)
		exception.message.contains(MANIFEST_KEY)
		pageFetchStatistics.get(PageFetchEvent.PERSISTENT_STORE_READ_FAILURE) == 1L

		where:
		response << [
				{ throw SdkClientException.create('network') },
				{ ResponseBytes.fromByteArray(GetObjectResponse.builder().build(), 'not gzip'.bytes) }
		]
	}

	void "counts page and write failures without throwing"() {
		given:
		start()

		when:
		String pageBody = s3PersistentPageCacheStore.loadPage(MEDIA_WIKI_SOURCE, TITLE)
		s3PersistentPageCacheStore.savePage(MEDIA_WIKI_SOURCE, TITLE, PAGE_BODY)
		s3PersistentPageCacheStore.deletePage(MEDIA_WIKI_SOURCE, TITLE)
		s3PersistentPageCacheStore.saveManifest(MEDIA_WIKI_SOURCE, [:])

		then:
		1 * s3ClientMock.getObjectAsBytes(_ as GetObjectRequest) >> { throw SdkClientException.create('network') }
		2 * s3ClientMock.putObject(_ as PutObjectRequest, _ as RequestBody) >> { throw SdkClientException.create('network') }
		1 * s3ClientMock.deleteObject(_ as DeleteObjectRequest) >> { throw SdkClientException.create('network') }
		0 * _
		pageBody == null
		pageFetchStatistics.get(PageFetchEvent.PERSISTENT_STORE_READ_FAILURE) == 1L
		pageFetchStatistics.get(PageFetchEvent.PERSISTENT_STORE_WRITE_FAILURE) == 2L
		pageFetchStatistics.get(PageFetchEvent.PERSISTENT_STORE_DELETE_FAILURE) == 1L
	}

	void "deletes page"() {
		given:
		start()

		when:
		s3PersistentPageCacheStore.deletePage(MEDIA_WIKI_SOURCE, TITLE)

		then:
		1 * s3ClientMock.deleteObject(_ as DeleteObjectRequest) >> { DeleteObjectRequest request ->
			assert request.bucket() == BUCKET
			assert request.key() == PAGE_KEY
			null
		}
		0 * _
	}

	void "saves manifest compressed, then loads it"() {
		given:
		start()
		Map<String, Instant> fetchTimes = [(TITLE): Instant.ofEpochMilli(1000L)]
		byte[] storedObject = null

		when:
		s3PersistentPageCacheStore.saveManifest(MEDIA_WIKI_SOURCE, fetchTimes)

		then:
		1 * s3ClientMock.putObject(_ as PutObjectRequest, _ as RequestBody) >> { PutObjectRequest request, RequestBody requestBody ->
			assert request.key() == MANIFEST_KEY
			storedObject = requestBody.contentStreamProvider().newStream().readAllBytes()
			null
		}
		0 * _
		gunzip(storedObject) == '1000\tSpock\n'

		when:
		Map<String, Instant> loadedFetchTimes = s3PersistentPageCacheStore.loadManifest(MEDIA_WIKI_SOURCE)

		then:
		1 * s3ClientMock.getObjectAsBytes(_ as GetObjectRequest) >> { GetObjectRequest request ->
			assert request.key() == MANIFEST_KEY
			ResponseBytes.fromByteArray(GetObjectResponse.builder().build(), storedObject)
		}
		0 * _
		loadedFetchTimes == fetchTimes
	}

	void "starts with an empty manifest when there is none yet"() {
		given:
		start()

		when:
		Map<String, Instant> manifest = s3PersistentPageCacheStore.loadManifest(MEDIA_WIKI_SOURCE)

		then:
		1 * s3ClientMock.getObjectAsBytes(_ as GetObjectRequest) >> { throw NoSuchKeyException.builder().build() }
		0 * _
		manifest == [:]
		pageFetchStatistics.get(PageFetchEvent.PERSISTENT_STORE_READ_FAILURE) == 0L
	}

	void "uses keys without prefix when none is set"() {
		given:
		persistentPageCacheS3Properties.prefix = null
		start()

		when:
		s3PersistentPageCacheStore.deletePage(MEDIA_WIKI_SOURCE, TITLE)

		then:
		1 * s3ClientMock.deleteObject(_ as DeleteObjectRequest) >> { DeleteObjectRequest request ->
			assert request.key() == PersistentPageCacheLayout.pagePath(MEDIA_WIKI_SOURCE, TITLE)
			null
		}
		0 * _
	}

	private void start() {
		s3ClientFactoryMock.create(*_) >> s3ClientMock
		s3PersistentPageCacheStore.afterPropertiesSet()
	}

	private static String gunzip(byte[] bytes) {
		new String(new GZIPInputStream(new ByteArrayInputStream(bytes)).readAllBytes(), StandardCharsets.UTF_8)
	}

}
