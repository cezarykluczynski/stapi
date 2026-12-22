package com.cezarykluczynski.stapi.etl.comics.creation.processor

import com.cezarykluczynski.stapi.etl.common.processor.CategoryTitlesExtractingProcessor
import com.cezarykluczynski.stapi.etl.mediawiki.dto.CategoryHeader
import com.cezarykluczynski.stapi.etl.mediawiki.dto.Page
import com.cezarykluczynski.stapi.etl.util.constant.CategoryTitle
import spock.lang.Specification

class ComicsCollectionsAndSeriesFilteringProcessorTest extends Specification {

	private CategoryTitlesExtractingProcessor categoryTitlesExtractingProcessorMock

	private ComicsCollectionsAndSeriesFilteringProcessor comicsCollectionsAndSeriesFilteringProcessor

	void setup() {
		categoryTitlesExtractingProcessorMock = Mock()
		comicsCollectionsAndSeriesFilteringProcessor = new ComicsCollectionsAndSeriesFilteringProcessor(categoryTitlesExtractingProcessorMock)
	}

	void "filters out collections and series"() {
		given:
		List<CategoryHeader> categoryHeaderList = [new CategoryHeader()]
		Page page = new Page(categories: categoryHeaderList)

		when:
		Page result = comicsCollectionsAndSeriesFilteringProcessor.process(page)

		then:
		1 * categoryTitlesExtractingProcessorMock.process(categoryHeaderList) >> [CategoryTitle.IDW_COMICS, categoryTitle]
		0 * _
		result == null

		where:
		categoryTitle << [CategoryTitle.COMIC_COLLECTIONS, CategoryTitle.PHOTONOVELS_COLLECTIONS, CategoryTitle.COMIC_SERIES,
				CategoryTitle.PHOTONOVEL_SERIES]
	}

	void "passes comics on"() {
		given:
		List<CategoryHeader> categoryHeaderList = [new CategoryHeader()]
		Page page = new Page(categories: categoryHeaderList)

		when:
		Page result = comicsCollectionsAndSeriesFilteringProcessor.process(page)

		then:
		1 * categoryTitlesExtractingProcessorMock.process(categoryHeaderList) >> [CategoryTitle.IDW_COMICS]
		0 * _
		result == page
	}

}
