package com.cezarykluczynski.stapi.etl.occupation.creation.service

import com.cezarykluczynski.stapi.etl.common.processor.CategoryTitlesExtractingProcessor
import com.cezarykluczynski.stapi.etl.common.service.CategorySortingService
import com.cezarykluczynski.stapi.etl.mediawiki.dto.CategoryHeader
import com.cezarykluczynski.stapi.etl.mediawiki.dto.Page
import com.cezarykluczynski.stapi.util.tool.RandomUtil
import com.google.common.collect.Lists
import com.cezarykluczynski.stapi.etl.mediawiki.dto.PageHeader
import com.cezarykluczynski.stapi.etl.util.constant.CategoryTitle
import spock.lang.Specification

class OccupationPageFilterTest extends Specification {

	private static final String TITLE = 'TITLE'

	private CategorySortingService categorySortingServiceMock

	private CategoryTitlesExtractingProcessor categoryTitlesExtractingProcessorMock

	private OccupationPageFilter occupationPageFilter

	void setup() {
		categorySortingServiceMock = Mock()
		categoryTitlesExtractingProcessorMock = Mock()
		occupationPageFilter = new OccupationPageFilter(categorySortingServiceMock, categoryTitlesExtractingProcessorMock)
	}

	void "returns true when page is sorted on top of a category for occupations"() {
		given:
		Page page = new Page()

		when:
		boolean shouldBeFilteredOut = occupationPageFilter.shouldBeFilteredOut(page)

		then:
		1 * categoryTitlesExtractingProcessorMock.process([]) >> []
		1 * categorySortingServiceMock.isSortedOnTopOfAnyOfCategories(page, _ as Collection) >> { Page pageArg, Collection<String> categories ->
			assert categories.contains('Occupations')
			assert categories.contains('Medical occupations')
			true
		}
		0 * _
		shouldBeFilteredOut
	}

	void "returns true when page title is among invalid titles"() {
		given:
		Page page = new Page(title: RandomUtil.randomItem(OccupationPageFilter.INVALID_TITLES))

		when:
		boolean shouldBeFilteredOut = occupationPageFilter.shouldBeFilteredOut(page)

		then:
		0 * _
		shouldBeFilteredOut
	}

	void "returns true when page title ends with suffix pointing to a group"() {
		given:
		Page page = new Page(title: "Some ${RandomUtil.randomItem(OccupationPageFilter.INVALID_SUFFIXES)}")

		when:
		boolean shouldBeFilteredOut = occupationPageFilter.shouldBeFilteredOut(page)

		then:
		0 * _
		shouldBeFilteredOut
	}

	void "returns true when invalid category is found"() {
		given:
		CategoryHeader categoryHeader = new CategoryHeader(title: RandomUtil.randomItem(OccupationPageFilter.INVALID_CATEGORIES))
		Page page = new Page(title: TITLE, categories: Lists.newArrayList(categoryHeader))

		when:
		boolean shouldBeFilteredOut = occupationPageFilter.shouldBeFilteredOut(page)

		then:
		1 * categoryTitlesExtractingProcessorMock.process([categoryHeader]) >> [categoryHeader.title]
		0 * _
		shouldBeFilteredOut
	}

	void "returns false when redirect path is empty and page is not sorted on top of categories for occupations, and no 'Lists' category is found"() {
		given:
		Page page = new Page(title: TITLE)

		when:
		boolean shouldBeFilteredOut = occupationPageFilter.shouldBeFilteredOut(page)

		then:
		1 * categorySortingServiceMock.isSortedOnTopOfAnyOfCategories(page, _ as Collection) >> false
		1 * categoryTitlesExtractingProcessorMock.process(Lists.newArrayList()) >> Lists.newArrayList()
		0 * _
		!shouldBeFilteredOut
	}

	void "returns false only for the first of redirects to the same page"() {
		given:
		Page enslaver = createRedirect('Enslaver', 1L)
		Page slave = createRedirect('Slave', 1L)
		Page dentist = createRedirect('Dentist', 2L)
		categoryTitlesExtractingProcessorMock.process(_) >> ['Crimes']

		expect:
		!occupationPageFilter.shouldBeFilteredOut(enslaver)
		occupationPageFilter.shouldBeFilteredOut(slave)
		!occupationPageFilter.shouldBeFilteredOut(dentist)
	}

	void "returns true for redirect to a page that is an occupation itself"() {
		given:
		Page page = createRedirect('Warp engineer', 1L)

		when:
		boolean shouldBeFilteredOut = occupationPageFilter.shouldBeFilteredOut(page)

		then:
		1 * categoryTitlesExtractingProcessorMock.process(page.categories) >> [CategoryTitle.OCCUPATIONS]
		0 * _
		shouldBeFilteredOut
	}

	void "returns true for redirect that is known to be a duplicate"() {
		expect:
		occupationPageFilter.shouldBeFilteredOut(createRedirect(RandomUtil.randomItem(OccupationPageFilter.INVALID_REDIRECTS), 1L))
	}

	private static Page createRedirect(String title, Long targetPageId) {
		new Page(title: 'Target', pageId: targetPageId, redirectPath: [new PageHeader(title: title)])
	}

}
