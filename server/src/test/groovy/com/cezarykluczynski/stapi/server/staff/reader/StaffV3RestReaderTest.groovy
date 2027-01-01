package com.cezarykluczynski.stapi.server.staff.reader

import com.cezarykluczynski.stapi.client.rest.model.StaffV3Full
import com.cezarykluczynski.stapi.client.rest.model.StaffV3FullResponse
import com.cezarykluczynski.stapi.model.staff.entity.Staff
import com.cezarykluczynski.stapi.server.common.validator.exceptions.MissingUIDException
import com.cezarykluczynski.stapi.server.common.validator.exceptions.UidNotFoundException
import com.cezarykluczynski.stapi.server.staff.dto.StaffV2RestBeanParams
import com.cezarykluczynski.stapi.server.staff.mapper.StaffFullRestMapper
import com.cezarykluczynski.stapi.server.staff.query.StaffRestQuery
import com.google.common.collect.Lists
import org.springframework.data.domain.Page
import spock.lang.Specification

class StaffV3RestReaderTest extends Specification {

	private static final String UID = 'UID'

	private StaffRestQuery staffRestQueryBuilderMock

	private StaffFullRestMapper staffFullRestMapperMock

	private StaffV3RestReader staffV3RestReader

	void setup() {
		staffRestQueryBuilderMock = Mock()
		staffFullRestMapperMock = Mock()
		staffV3RestReader = new StaffV3RestReader(staffRestQueryBuilderMock, staffFullRestMapperMock)
	}

	void "passed UID to queryBuilder, then to mapper, and returns result"() {
		given:
		StaffV3Full staffV3Full = Mock()
		Staff staff = Mock()
		List<Staff> staffList = Lists.newArrayList(staff)
		Page<Staff> staffPage = Mock()

		when:
		StaffV3FullResponse staffResponseOutput = staffV3RestReader.readFull(UID)

		then:
		1 * staffRestQueryBuilderMock.query(_ as StaffV2RestBeanParams) >> {
			StaffV2RestBeanParams staffRestBeanParams ->
				assert staffRestBeanParams.uid == UID
				staffPage
		}
		1 * staffPage.content >> staffList
		1 * staffFullRestMapperMock.mapV3Full(staff) >> staffV3Full
		0 * _
		staffResponseOutput.staff == staffV3Full
	}

	void "throws exception when there is no entity with the given UID"() {
		given:
		Page<Staff> staffPage = Mock()

		when:
		staffV3RestReader.readFull(UID)

		then:
		1 * staffRestQueryBuilderMock.query(_ as StaffV2RestBeanParams) >> staffPage
		1 * staffPage.content >> []
		0 * _
		thrown(UidNotFoundException)
	}

	void "requires UID in full request"() {
		when:
		staffV3RestReader.readFull(null)

		then:
		thrown(MissingUIDException)
	}

}
