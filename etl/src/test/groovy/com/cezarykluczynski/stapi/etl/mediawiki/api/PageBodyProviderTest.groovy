package com.cezarykluczynski.stapi.etl.mediawiki.api

import com.cezarykluczynski.stapi.etl.mediawiki.api.enums.MediaWikiSource
import com.cezarykluczynski.stapi.etl.mediawiki.cache.persistent.PersistentPageCache
import com.cezarykluczynski.stapi.etl.mediawiki.connector.bliki.BlikiConnector
import spock.lang.Specification

import java.time.Instant

class PageBodyProviderTest extends Specification {

	private static final String TITLE = 'Spock'
	private static final MediaWikiSource MEDIA_WIKI_SOURCE = MediaWikiSource.MEMORY_ALPHA_EN
	private static final String PAGE_BODY = '<api><parse title="Spock"></parse></api>'

	private BlikiConnector blikiConnectorMock

	private PersistentPageCache persistentPageCacheMock

	private PageBodyProvider pageBodyProvider

	void setup() {
		blikiConnectorMock = Mock()
		persistentPageCacheMock = Mock()
		pageBodyProvider = new PageBodyProvider(blikiConnectorMock, persistentPageCacheMock)
	}

	void "returns page from persistent page cache, without fetching it"() {
		when:
		String pageBody = pageBodyProvider.getPage(TITLE, MEDIA_WIKI_SOURCE)

		then:
		1 * persistentPageCacheMock.get(TITLE, MEDIA_WIKI_SOURCE) >> PAGE_BODY
		0 * _
		pageBody == PAGE_BODY
	}

	void "fetches page missing from persistent page cache, and stores it with the time its fetch started"() {
		given:
		Instant beforeFetch = Instant.now()
		Instant fetchStart

		when:
		String pageBody = pageBodyProvider.getPage(TITLE, MEDIA_WIKI_SOURCE)

		then:
		1 * persistentPageCacheMock.get(TITLE, MEDIA_WIKI_SOURCE) >> null

		then:
		1 * blikiConnectorMock.getPage(TITLE, MEDIA_WIKI_SOURCE) >> PAGE_BODY

		then:
		1 * persistentPageCacheMock.put(TITLE, MEDIA_WIKI_SOURCE, PAGE_BODY, _ as Instant) >> { String title, MediaWikiSource source,
				String body, Instant start ->
			fetchStart = start
		}
		0 * _
		pageBody == PAGE_BODY
		!fetchStart.isBefore(beforeFetch)
	}

	void "gets page info from the wiki"() {
		when:
		String pageInfo = pageBodyProvider.getPageInfo(TITLE, MEDIA_WIKI_SOURCE)

		then:
		1 * blikiConnectorMock.getPageInfo(TITLE, MEDIA_WIKI_SOURCE) >> PAGE_BODY
		0 * _
		pageInfo == PAGE_BODY
	}

}
