package com.cezarykluczynski.stapi.server.literature.dto

import com.cezarykluczynski.stapi.server.common.dto.AbstractsRestBeanParamsTest
import com.cezarykluczynski.stapi.server.common.dto.PageSortBeanParams
import spock.lang.Unroll

class LiteratureRestBeanParamsTest extends AbstractsRestBeanParamsTest {

	void "creates LiteratureRestBeanParams from PageSortBeanParams"() {
		when:
		LiteratureRestBeanParams literatureRestBeanParams = LiteratureRestBeanParams.fromPageSortBeanParams(new PageSortBeanParams(
				pageNumber: PAGE_NUMBER,
				pageSize: PAGE_SIZE,
				sort: SORT
		))

		then:
		literatureRestBeanParams.pageNumber == PAGE_NUMBER
		literatureRestBeanParams.pageSize == PAGE_SIZE
		literatureRestBeanParams.sort == SORT
	}

	void "creates null LiteratureRestBeanParams from null PageSortBeanParams"() {
		when:
		LiteratureRestBeanParams literatureRestBeanParams = LiteratureRestBeanParams.fromPageSortBeanParams null

		then:
		literatureRestBeanParams == null
	}

	@Unroll('title is #result when title parameter is #title, and name parameter is #name')
	void "reads title from the documented parameter, or from the one used in the past"() {
		expect:
		new LiteratureRestBeanParams(title: title, name: name).title == result

		where:
		title   | name   | result
		'TITLE' | null   | 'TITLE'
		null    | 'NAME' | 'NAME'
		'TITLE' | 'NAME' | 'TITLE'
		null    | null   | null
	}

}
