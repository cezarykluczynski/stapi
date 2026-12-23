package com.cezarykluczynski.stapi.etl.spacecraft.creation.service

import com.cezarykluczynski.stapi.etl.common.processor.CategoryTitlesExtractingProcessor
import com.cezarykluczynski.stapi.etl.common.service.CategorySortingService
import com.cezarykluczynski.stapi.etl.mediawiki.dto.CategoryHeader
import com.cezarykluczynski.stapi.etl.mediawiki.dto.Page
import com.cezarykluczynski.stapi.etl.mediawiki.dto.PageHeader
import com.cezarykluczynski.stapi.etl.util.constant.CategoryTitle
import com.cezarykluczynski.stapi.util.tool.RandomUtil
import com.google.common.collect.Lists
import spock.lang.Specification

class SpacecraftPageFilterTest extends Specification {

	private CategorySortingService categorySortingServiceMock

	private CategoryTitlesExtractingProcessor categoryTitlesExtractingProcessorMock

	private SpacecraftPageFilter starshipPageFilter

	void setup() {
		categorySortingServiceMock = Mock()
		categoryTitlesExtractingProcessorMock = Mock()
		starshipPageFilter = new SpacecraftPageFilter(categorySortingServiceMock, categoryTitlesExtractingProcessorMock)
	}

	void "returns true when redirect path is not empty"() {
		given:
		PageHeader pageHeader = Mock()
		Page page = new Page(redirectPath: Lists.newArrayList(pageHeader))

		when:
		boolean shouldBeFilteredOut = starshipPageFilter.shouldBeFilteredOut(page)

		then:
		0 * _
		shouldBeFilteredOut
	}

	void "returns true when page is sorted on top of any category"() {
		given:
		Page page = new Page()

		when:
		boolean shouldBeFilteredOut = starshipPageFilter.shouldBeFilteredOut(page)

		then:
		1 * categoryTitlesExtractingProcessorMock.process([]) >> []
		1 * categorySortingServiceMock.isSortedOnTopOfAnyCategory(page) >> true
		0 * _
		shouldBeFilteredOut
	}

	void "returns true when page is a planet or a star system"() {
		given:
		List<CategoryHeader> categoryHeaderList = Lists.newArrayList(Mock(CategoryHeader))
		Page page = new Page(categories: categoryHeaderList)

		when:
		boolean shouldBeFilteredOut = starshipPageFilter.shouldBeFilteredOut(page)

		then:
		1 * categoryTitlesExtractingProcessorMock.process(categoryHeaderList) >> [CategoryTitle.OUTPOSTS, categoryTitle]
		0 * _
		shouldBeFilteredOut

		where:
		categoryTitle << [CategoryTitle.PLANETS, CategoryTitle.STAR_SYSTEMS]
	}

	void "returns false when page is an outpost, and is not sorted on top of any category"() {
		given:
		List<CategoryHeader> categoryHeaderList = Lists.newArrayList(Mock(CategoryHeader))
		Page page = new Page(categories: categoryHeaderList)

		when:
		boolean shouldBeFilteredOut = starshipPageFilter.shouldBeFilteredOut(page)

		then:
		1 * categoryTitlesExtractingProcessorMock.process(categoryHeaderList) >> [CategoryTitle.OUTPOSTS]
		1 * categorySortingServiceMock.isSortedOnTopOfAnyCategory(page) >> false
		0 * _
		!shouldBeFilteredOut
	}

	void "returns true when page name starts with 'Unnamed'"() {
		given:
		Page page = new Page(title: 'Unnamed Nova class starships')

		when:
		boolean shouldBeFilteredOut = starshipPageFilter.shouldBeFilteredOut(page)

		then:
		shouldBeFilteredOut
	}

	void "returns true when page title is on list of title to filter out"() {
		given:
		Page page = new Page(title: RandomUtil.randomItem(SpacecraftPageFilter.INVALID_TITLES))

		when:
		boolean shouldBeFilteredOut = starshipPageFilter.shouldBeFilteredOut(page)

		then:
		shouldBeFilteredOut
	}

}
