package com.cezarykluczynski.stapi.etl.mediawiki.cache.persistent

import com.cezarykluczynski.stapi.etl.mediawiki.api.enums.MediaWikiSource
import com.cezarykluczynski.stapi.etl.mediawiki.statistics.PageFetchEvent
import com.cezarykluczynski.stapi.etl.mediawiki.statistics.PageFetchStatistics
import com.cezarykluczynski.stapi.util.exception.StapiRuntimeException
import org.springframework.batch.core.step.StepExecution
import spock.lang.Specification

import java.time.Instant

class PersistentPageCacheTest extends Specification {

	private static final MediaWikiSource MEDIA_WIKI_SOURCE = MediaWikiSource.MEMORY_ALPHA_EN
	private static final String TITLE = 'Spock'
	private static final String PAGE_BODY = '<api><parse title="Spock" pageid="1"></parse></api>'
	private static final String ERROR_BODY = '<api><error code="missingtitle" info="The page you specified doesn\'t exist" /></api>'
	private static final Instant FETCH_START = Instant.parse('2026-12-01T12:00:00Z')

	private PersistentPageCacheStore persistentPageCacheStoreMock

	private PersistentPageCacheValidator persistentPageCacheValidatorMock

	private PageFetchStatistics pageFetchStatistics

	void setup() {
		persistentPageCacheStoreMock = Mock()
		persistentPageCacheValidatorMock = Mock()
		pageFetchStatistics = new PageFetchStatistics()
	}

	void "requires a directory when enabled"() {
		when:
		createCache(new PersistentPageCacheProperties(enabled: true))

		then:
		thrown(StapiRuntimeException)
	}

	void "does not require a directory with the S3 store"() {
		when:
		createCache(new PersistentPageCacheProperties(enabled: true, store: PersistentPageCacheProperties.STORE_S3))

		then:
		notThrown(StapiRuntimeException)
	}

	void "does nothing when disabled"() {
		given:
		PersistentPageCache persistentPageCache = createCache(new PersistentPageCacheProperties())

		when:
		String pageBody = persistentPageCache.get(TITLE, MEDIA_WIKI_SOURCE)
		persistentPageCache.put(TITLE, MEDIA_WIKI_SOURCE, PAGE_BODY, FETCH_START)
		persistentPageCache.stepEnded(Mock(StepExecution))

		then:
		0 * _
		pageBody == null
	}

	void "uses all cached pages when they are not validated"() {
		given:
		PersistentPageCache persistentPageCache = createCache(new PersistentPageCacheProperties(enabled: true, directory: 'cache', validated: false))

		when:
		String pageBody = persistentPageCache.get(TITLE, MEDIA_WIKI_SOURCE)

		then:
		1 * persistentPageCacheStoreMock.loadManifest(MEDIA_WIKI_SOURCE) >> [(TITLE): FETCH_START]
		1 * persistentPageCacheStoreMock.loadPage(MEDIA_WIKI_SOURCE, TITLE) >> PAGE_BODY
		0 * _
		pageBody == PAGE_BODY
	}

	void "on first use for a source, validates cached pages and removes stale ones"() {
		given:
		PersistentPageCache persistentPageCache = createEnabledCache()

		when:
		String pageBody = persistentPageCache.get(TITLE, MEDIA_WIKI_SOURCE)

		then:
		1 * persistentPageCacheStoreMock.loadManifest(MEDIA_WIKI_SOURCE) >> [(TITLE): FETCH_START, 'Kirk': FETCH_START]
		1 * persistentPageCacheValidatorMock.findStale(MEDIA_WIKI_SOURCE, [(TITLE): FETCH_START, 'Kirk': FETCH_START]) >> (['Kirk'] as Set)
		1 * persistentPageCacheStoreMock.deletePage(MEDIA_WIKI_SOURCE, 'Kirk')
		1 * persistentPageCacheStoreMock.saveManifest(MEDIA_WIKI_SOURCE, [(TITLE): FETCH_START])
		1 * persistentPageCacheStoreMock.loadPage(MEDIA_WIKI_SOURCE, TITLE) >> PAGE_BODY
		0 * _
		pageBody == PAGE_BODY
		pageFetchStatistics.get(PageFetchEvent.PERSISTENT_CACHE_HIT) == 1

		when: 'a stale page is requested, and the source is used again'
		String stalePageBody = persistentPageCache.get('Kirk', MEDIA_WIKI_SOURCE)

		then: 'it is a miss, and validation does not run again'
		0 * _
		stalePageBody == null
		pageFetchStatistics.get(PageFetchEvent.PERSISTENT_CACHE_MISS) == 1

		when: 'the cached page is requested again'
		String pageBodyAgain = persistentPageCache.get(TITLE, MEDIA_WIKI_SOURCE)

		then: 'only the page is read; the manifest is neither loaded nor validated again'
		1 * persistentPageCacheStoreMock.loadPage(MEDIA_WIKI_SOURCE, TITLE) >> PAGE_BODY
		0 * _
		pageBodyAgain == PAGE_BODY
		pageFetchStatistics.get(PageFetchEvent.PERSISTENT_CACHE_HIT) == 2
	}

	void "does not replace the stored manifest after it could not be loaded"() {
		given:
		PersistentPageCache persistentPageCache = createCache(new PersistentPageCacheProperties(enabled: true, directory: 'directory'))

		when:
		persistentPageCache.get(TITLE, MEDIA_WIKI_SOURCE)

		then:
		1 * persistentPageCacheStoreMock.loadManifest(MEDIA_WIKI_SOURCE) >> { throw new StapiRuntimeException('manifest') }
		0 * _
		thrown(StapiRuntimeException)

		when:
		persistentPageCache.stepEnded(Mock(StepExecution))
		persistentPageCache.saveManifests()

		then:
		0 * _
	}

	void "skips validation when nothing is cached yet"() {
		given:
		PersistentPageCache persistentPageCache = createEnabledCache()

		when:
		String pageBody = persistentPageCache.get(TITLE, MEDIA_WIKI_SOURCE)

		then:
		1 * persistentPageCacheStoreMock.loadManifest(MEDIA_WIKI_SOURCE) >> [:]
		0 * _
		pageBody == null
		pageFetchStatistics.get(PageFetchEvent.PERSISTENT_CACHE_MISS) == 1
	}

	void "treats a page whose file is gone as a miss"() {
		given:
		PersistentPageCache persistentPageCache = createEnabledCache()

		when:
		String pageBody = persistentPageCache.get("$TITLE#Early life", MEDIA_WIKI_SOURCE)

		then: 'the section part of the title is ignored'
		1 * persistentPageCacheStoreMock.loadManifest(MEDIA_WIKI_SOURCE) >> [(TITLE): FETCH_START]
		1 * persistentPageCacheValidatorMock.findStale(MEDIA_WIKI_SOURCE, _) >> ([] as Set)
		1 * persistentPageCacheStoreMock.saveManifest(MEDIA_WIKI_SOURCE, [(TITLE): FETCH_START])
		1 * persistentPageCacheStoreMock.loadPage(MEDIA_WIKI_SOURCE, TITLE) >> null
		0 * _
		pageBody == null
		pageFetchStatistics.get(PageFetchEvent.PERSISTENT_CACHE_MISS) == 1

		when:
		persistentPageCache.saveManifests()

		then: 'the page is no longer in the manifest'
		1 * persistentPageCacheStoreMock.saveManifest(MEDIA_WIKI_SOURCE, [:])
		0 * _
	}

	void "stores pages, but not error responses, and saves manifests after each step"() {
		given:
		PersistentPageCache persistentPageCache = createEnabledCache()

		when:
		persistentPageCache.put(TITLE, MEDIA_WIKI_SOURCE, PAGE_BODY, FETCH_START)
		persistentPageCache.put('Missing', MEDIA_WIKI_SOURCE, ERROR_BODY, FETCH_START)
		persistentPageCache.put('Null', MEDIA_WIKI_SOURCE, null, FETCH_START)

		then:
		1 * persistentPageCacheStoreMock.loadManifest(MEDIA_WIKI_SOURCE) >> [:]
		1 * persistentPageCacheStoreMock.savePage(MEDIA_WIKI_SOURCE, TITLE, PAGE_BODY)
		0 * _
		pageFetchStatistics.get(PageFetchEvent.PERSISTENT_CACHE_STORE) == 1

		when:
		persistentPageCache.stepEnded(Mock(StepExecution))

		then:
		1 * persistentPageCacheStoreMock.saveManifest(MEDIA_WIKI_SOURCE, [(TITLE): FETCH_START])
		0 * _
	}

	void "saves manifests every 500 stored pages"() {
		given:
		PersistentPageCache persistentPageCache = createEnabledCache()

		when:
		(1..500).each { persistentPageCache.put("Page $it", MEDIA_WIKI_SOURCE, PAGE_BODY, FETCH_START) }

		then:
		1 * persistentPageCacheStoreMock.loadManifest(MEDIA_WIKI_SOURCE) >> [:]
		500 * persistentPageCacheStoreMock.savePage(MEDIA_WIKI_SOURCE, _, PAGE_BODY)
		1 * persistentPageCacheStoreMock.saveManifest(MEDIA_WIKI_SOURCE, _) >> { MediaWikiSource source, Map<String, Instant> fetchTimes ->
			assert fetchTimes.size() == 500
		}
		0 * _
	}

	void "does nothing when step starts"() {
		when:
		createEnabledCache().stepStarted(Mock(StepExecution))

		then:
		0 * _
	}

	private PersistentPageCache createEnabledCache() {
		createCache(new PersistentPageCacheProperties(enabled: true, directory: 'cache'))
	}

	private PersistentPageCache createCache(PersistentPageCacheProperties persistentPageCacheProperties) {
		new PersistentPageCache(persistentPageCacheProperties, persistentPageCacheStoreMock, persistentPageCacheValidatorMock,
				pageFetchStatistics)
	}

}
