package com.cezarykluczynski.stapi.etl.mediawiki.statistics

import spock.lang.Specification

class PageFetchStatisticsTest extends Specification {

	private PageFetchStatistics pageFetchStatistics

	void setup() {
		pageFetchStatistics = new PageFetchStatistics()
	}

	void "counts events and wiki time, until reset"() {
		when:
		pageFetchStatistics.record(PageFetchEvent.PARSE_REQUEST)
		pageFetchStatistics.record(PageFetchEvent.PARSE_REQUEST)
		pageFetchStatistics.record(PageFetchEvent.WIKI_REQUEST)
		pageFetchStatistics.addWikiMillis(1500)
		pageFetchStatistics.addWikiMillis(500)

		then:
		pageFetchStatistics.get(PageFetchEvent.PARSE_REQUEST) == 2
		pageFetchStatistics.get(PageFetchEvent.WIKI_REQUEST) == 1
		pageFetchStatistics.get(PageFetchEvent.PAGE_REQUESTED) == 0
		pageFetchStatistics.wikiMillis == 2000

		when:
		pageFetchStatistics.reset()

		then:
		PageFetchEvent.values().every { pageFetchStatistics.get(it) == 0 }
		pageFetchStatistics.wikiMillis == 0
	}

}
