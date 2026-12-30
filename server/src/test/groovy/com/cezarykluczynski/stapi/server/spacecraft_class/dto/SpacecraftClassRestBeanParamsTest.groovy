package com.cezarykluczynski.stapi.server.spacecraft_class.dto

import com.cezarykluczynski.stapi.server.common.dto.AbstractsRestBeanParamsTest
import com.cezarykluczynski.stapi.server.common.dto.PageSortBeanParams
import spock.lang.Unroll

class SpacecraftClassRestBeanParamsTest extends AbstractsRestBeanParamsTest {

	void "creates SpacecraftClassRestBeanParams from PageSortBeanParams"() {
		when:
		SpacecraftClassRestBeanParams spacecraftClassRestBeanParams = SpacecraftClassRestBeanParams.fromPageSortBeanParams(new PageSortBeanParams(
				pageNumber: PAGE_NUMBER,
				pageSize: PAGE_SIZE,
				sort: SORT
		))

		then:
		spacecraftClassRestBeanParams.pageNumber == PAGE_NUMBER
		spacecraftClassRestBeanParams.pageSize == PAGE_SIZE
		spacecraftClassRestBeanParams.sort == SORT
	}

	void "creates null SpacecraftClassRestBeanParams from null PageSortBeanParams"() {
		when:
		SpacecraftClassRestBeanParams spacecraftClassRestBeanParams = SpacecraftClassRestBeanParams.fromPageSortBeanParams null

		then:
		spacecraftClassRestBeanParams == null
	}

	@Unroll('warpCapable is #result when warpCapable parameter is #warpCapable, and warpCapableSpecies parameter is #warpCapableSpecies')
	void "reads whether spacecraft class is warp capable from both parameters"() {
		expect:
		new SpacecraftClassRestBeanParams(warpCapable: warpCapable, warpCapableSpecies: warpCapableSpecies).warpCapable == result

		where:
		warpCapable | warpCapableSpecies | result
		true        | null               | true
		null        | true               | true
		null        | false              | false
		false       | true               | false
		null        | null               | null
	}

}
