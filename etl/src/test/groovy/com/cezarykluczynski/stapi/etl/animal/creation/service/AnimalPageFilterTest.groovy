package com.cezarykluczynski.stapi.etl.animal.creation.service

import com.cezarykluczynski.stapi.etl.common.processor.CategoryTitlesExtractingProcessor
import com.cezarykluczynski.stapi.etl.common.service.CategorySortingService
import com.cezarykluczynski.stapi.etl.util.constant.CategoryTitle
import com.cezarykluczynski.stapi.etl.mediawiki.dto.CategoryHeader
import com.cezarykluczynski.stapi.etl.mediawiki.dto.Page
import com.cezarykluczynski.stapi.etl.mediawiki.dto.PageHeader
import com.cezarykluczynski.stapi.util.tool.RandomUtil
import com.google.common.collect.Lists
import spock.lang.Specification

class AnimalPageFilterTest extends Specification {

	private CategorySortingService categorySortingServiceMock

	private CategoryTitlesExtractingProcessor categoryTitlesExtractingProcessorMock

	private AnimalPageFilter animalPageFilter

	void setup() {
		categorySortingServiceMock = Mock()
		categoryTitlesExtractingProcessorMock = Mock()
		animalPageFilter = new AnimalPageFilter(categorySortingServiceMock, categoryTitlesExtractingProcessorMock)
	}

	void "returns true when redirect path is not empty"() {
		given:
		PageHeader pageHeader = Mock()
		Page page = new Page(redirectPath: Lists.newArrayList(pageHeader))

		when:
		boolean shouldBeFilteredOut = animalPageFilter.shouldBeFilteredOut(page)

		then:
		0 * _
		shouldBeFilteredOut
	}

	void "returns true when page is sorted on top of any category"() {
		given:
		Page page = new Page()

		when:
		boolean shouldBeFilteredOut = animalPageFilter.shouldBeFilteredOut(page)

		then:
		1 * categoryTitlesExtractingProcessorMock.process([]) >> []
		1 * categorySortingServiceMock.isSortedOnTopOfAnyCategory(page) >> true
		0 * _
		shouldBeFilteredOut
	}

	void "returns true when an individual animal's category is found"() {
		given:
		CategoryHeader categoryHeader = Mock()
		List<CategoryHeader> categoryHeaderList = Lists.newArrayList(categoryHeader)
		Page page = new Page(categories: categoryHeaderList)

		when:
		boolean shouldBeFilteredOut = animalPageFilter.shouldBeFilteredOut(page)

		then:
		1 * categoryTitlesExtractingProcessorMock.process(categoryHeaderList) >> Lists.newArrayList(categoryTitle)
		0 * _
		shouldBeFilteredOut

		where:
		categoryTitle << [CategoryTitle.FICTIONAL_CHARACTERS, CategoryTitle.MYTHOLOGICAL_FIGURES]
	}

	void "returns false when page is in felines category"() {
		given:
		CategoryHeader categoryHeader = Mock()
		List<CategoryHeader> categoryHeaderList = Lists.newArrayList(categoryHeader)
		Page page = new Page(title: 'Caitian', categories: categoryHeaderList)

		when:
		boolean shouldBeFilteredOut = animalPageFilter.shouldBeFilteredOut(page)

		then:
		1 * categoryTitlesExtractingProcessorMock.process(categoryHeaderList) >> Lists.newArrayList(CategoryTitle.SPECIES, CategoryTitle.FELINES)
		1 * categorySortingServiceMock.isSortedOnTopOfAnyCategory(page) >> false
		0 * _
		!shouldBeFilteredOut
	}

	void "should return true when page title starts with 'Unnamed'"() {
		given:
		Page page = new Page(title: 'Unnamed animals')

		when:
		boolean shouldBeFilteredOut = animalPageFilter.shouldBeFilteredOut(page)

		then:
		0 * _
		shouldBeFilteredOut
	}

	void "should return true when page title is among invalid titles"() {
		given:
		Page page = new Page(title: RandomUtil.randomItem(AnimalPageFilter.INVALID_TITLES))

		when:
		boolean shouldBeFilteredOut = animalPageFilter.shouldBeFilteredOut(page)

		then:
		0 * _
		shouldBeFilteredOut
	}

	@SuppressWarnings('BracesForMethod')
	void """returns false when redirect path is empty, and page is not sorted on top of any category,
			and 'Individual_animals' category is not found"""() {
		given:
		Page page = new Page()

		when:
		boolean shouldBeFilteredOut = animalPageFilter.shouldBeFilteredOut(page)

		then:
		1 * categorySortingServiceMock.isSortedOnTopOfAnyCategory(page) >> false
		1 * categoryTitlesExtractingProcessorMock.process([]) >> []
		0 * _
		!shouldBeFilteredOut
	}

}
