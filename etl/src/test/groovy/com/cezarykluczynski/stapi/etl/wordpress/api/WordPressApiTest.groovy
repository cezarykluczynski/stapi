package com.cezarykluczynski.stapi.etl.wordpress.api

import com.cezarykluczynski.stapi.etl.wordpress.api.enums.WordPressSource
import com.cezarykluczynski.stapi.etl.wordpress.connector.WordPressConnector
import com.cezarykluczynski.stapi.etl.wordpress.connector.WordPressPageMapper
import com.cezarykluczynski.stapi.etl.wordpress.connector.dto.WordPressPageResponse
import com.cezarykluczynski.stapi.etl.wordpress.connector.dto.WordPressPagedResponse
import com.cezarykluczynski.stapi.etl.wordpress.dto.Page
import com.google.common.collect.Lists
import spock.lang.Specification

class WordPressApiTest extends Specification {

	private static final WordPressSource WORD_PRESS_SOURCE = WordPressSource.STAR_TREK_CARDS
	private static final String PAGE_ID = 'PAGE_ID'

	private WordPressConnector wordPressConnectorMock

	private WordPressPageMapper wordPressPageMapperMock

	private WordPressApi wordPressApi

	void setup() {
		wordPressConnectorMock = Mock()
		wordPressPageMapperMock = Mock()
		wordPressApi = new WordPressApi(wordPressConnectorMock, wordPressPageMapperMock)
	}

	void "gets all pages from a WordPress API"() {
		given:
		WordPressPageResponse wordPressPage1 = Mock()
		WordPressPageResponse wordPressPage2 = Mock()
		Page page1 = Mock()
		Page page2 = Mock()
		WordPressPagedResponse pagePagedResponse1 = new WordPressPagedResponse(Lists.newArrayList(wordPressPage1), true)
		WordPressPagedResponse pagePagedResponse2 = new WordPressPagedResponse(Lists.newArrayList(wordPressPage2), true)
		WordPressPagedResponse pagePagedResponse3 = new WordPressPagedResponse(Lists.newArrayList(), true)

		when:
		List<Page> pageList = wordPressApi.getAllPagesUnderPage(PAGE_ID, WordPressSource.STAR_TREK_CARDS)

		then:
		1 * wordPressConnectorMock.getPagesUnderPage(PAGE_ID, 1, WORD_PRESS_SOURCE) >> pagePagedResponse1
		1 * wordPressConnectorMock.getPagesUnderPage(PAGE_ID, 2, WORD_PRESS_SOURCE) >> pagePagedResponse2
		1 * wordPressConnectorMock.getPagesUnderPage(PAGE_ID, 3, WORD_PRESS_SOURCE) >> pagePagedResponse3
		1 * wordPressPageMapperMock.map(wordPressPage1) >> page1
		1 * wordPressPageMapperMock.map(wordPressPage2) >> page2
		0 * _
		pageList.size() == 2
		pageList.contains page1
		pageList.contains page2
	}

	void "stops when there is no next page"() {
		given:
		WordPressPageResponse wordPressPage = Mock()
		Page page = Mock()
		WordPressPagedResponse pagePagedResponse = new WordPressPagedResponse(Lists.newArrayList(wordPressPage), false)

		when:
		List<Page> pageList = wordPressApi.getAllPagesUnderPage(PAGE_ID, WordPressSource.STAR_TREK_CARDS)

		then:
		1 * wordPressConnectorMock.getPagesUnderPage(PAGE_ID, 1, WORD_PRESS_SOURCE) >> pagePagedResponse
		1 * wordPressPageMapperMock.map(wordPressPage) >> page
		0 * _
		pageList == [page]
	}

}
