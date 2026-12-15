package com.cezarykluczynski.stapi.etl.mediawiki.cache.persistent

import com.cezarykluczynski.stapi.etl.mediawiki.api.enums.MediaWikiSource
import com.cezarykluczynski.stapi.etl.mediawiki.connector.bliki.BlikiConnector
import spock.lang.Specification

import java.time.Instant

class PersistentPageCacheValidatorTest extends Specification {

	private static final MediaWikiSource MEDIA_WIKI_SOURCE = MediaWikiSource.MEMORY_ALPHA_EN
	private static final Instant FETCHED = Instant.parse('2026-12-01T12:00:00Z')

	private BlikiConnector blikiConnectorMock

	private PersistentPageCacheValidator persistentPageCacheValidator

	void setup() {
		blikiConnectorMock = Mock()
		persistentPageCacheValidator = new PersistentPageCacheValidator(blikiConnectorMock)
	}

	void "finds pages that were touched after fetch, are missing, are invalid, or were not returned"() {
		given:
		Map<String, Instant> fetchTimes = [
				'Unchanged': FETCHED,
				'Edited': FETCHED,
				'Touched_just_before_fetch': FETCHED,
				'Deleted': FETCHED,
				'Bad<title': FETCHED,
				'Not returned': FETCHED]
		String response = '''<?xml version="1.0"?><api batchcomplete=""><query>
<normalized><n from="Touched_just_before_fetch" to="Touched just before fetch" /></normalized>
<pages>
<page _idx="1" pageid="1" ns="0" title="Unchanged" touched="2026-11-30T12:00:00Z" lastrevid="10" />
<page _idx="2" pageid="2" ns="0" title="Edited" touched="2026-12-02T08:00:00Z" lastrevid="11" />
<page _idx="3" pageid="3" ns="0" title="Touched just before fetch" touched="2026-12-01T11:59:30Z" lastrevid="12" />
<page _idx="-1" ns="0" title="Deleted" missing="" />
<page _idx="-2" title="Bad&lt;title" invalidreason="invalid" invalid="" />
</pages></query></api>'''

		when:
		Set<String> stale = persistentPageCacheValidator.findStale(MEDIA_WIKI_SOURCE, fetchTimes)

		then:
		1 * blikiConnectorMock.readXML({ Map<String, String> params ->
			params.action == 'query' && params.prop == 'info' && params.titles.split('\\|') as Set == fetchTimes.keySet()
		}, MEDIA_WIKI_SOURCE) >> response
		0 * _
		stale == ['Edited', 'Touched_just_before_fetch', 'Deleted', 'Bad<title', 'Not returned'] as Set
	}

	void "asks about at most 50 pages per request"() {
		given:
		Map<String, Instant> fetchTimes = (1..120).collectEntries { ["Page $it".toString(), FETCHED] }

		when:
		Set<String> stale = persistentPageCacheValidator.findStale(MEDIA_WIKI_SOURCE, fetchTimes)

		then:
		3 * blikiConnectorMock.readXML({ Map<String, String> params -> params.titles.split('\\|').length <= 50 }, MEDIA_WIKI_SOURCE) >>
				'<api><query><pages></pages></query></api>'
		0 * _
		stale == fetchTimes.keySet()
	}

}
