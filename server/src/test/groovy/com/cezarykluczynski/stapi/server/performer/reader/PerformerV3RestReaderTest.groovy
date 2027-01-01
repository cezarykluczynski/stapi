package com.cezarykluczynski.stapi.server.performer.reader

import com.cezarykluczynski.stapi.client.rest.model.PerformerV3Full
import com.cezarykluczynski.stapi.client.rest.model.PerformerV3FullResponse
import com.cezarykluczynski.stapi.model.performer.entity.Performer
import com.cezarykluczynski.stapi.server.common.validator.exceptions.MissingUIDException
import com.cezarykluczynski.stapi.server.common.validator.exceptions.UidNotFoundException
import com.cezarykluczynski.stapi.server.performer.dto.PerformerV2RestBeanParams
import com.cezarykluczynski.stapi.server.performer.mapper.PerformerFullRestMapper
import com.cezarykluczynski.stapi.server.performer.query.PerformerRestQuery
import com.google.common.collect.Lists
import org.springframework.data.domain.Page
import spock.lang.Specification

class PerformerV3RestReaderTest extends Specification {

	private static final String UID = 'UID'

	private PerformerRestQuery performerRestQueryBuilderMock

	private PerformerFullRestMapper performerFullRestMapperMock

	private PerformerV3RestReader performerV3RestReader

	void setup() {
		performerRestQueryBuilderMock = Mock()
		performerFullRestMapperMock = Mock()
		performerV3RestReader = new PerformerV3RestReader(performerRestQueryBuilderMock, performerFullRestMapperMock)
	}

	void "passed UID to queryBuilder, then to mapper, and returns result"() {
		given:
		PerformerV3Full performerV3Full = Mock()
		Performer performer = Mock()
		List<Performer> performerList = Lists.newArrayList(performer)
		Page<Performer> performerPage = Mock()

		when:
		PerformerV3FullResponse performerResponseOutput = performerV3RestReader.readFull(UID)

		then:
		1 * performerRestQueryBuilderMock.query(_ as PerformerV2RestBeanParams) >> {
			PerformerV2RestBeanParams performerRestBeanParams ->
				assert performerRestBeanParams.uid == UID
				performerPage
		}
		1 * performerPage.content >> performerList
		1 * performerFullRestMapperMock.mapV3Full(performer) >> performerV3Full
		0 * _
		performerResponseOutput.performer == performerV3Full
	}

	void "throws exception when there is no entity with the given UID"() {
		given:
		Page<Performer> performerPage = Mock()

		when:
		performerV3RestReader.readFull(UID)

		then:
		1 * performerRestQueryBuilderMock.query(_ as PerformerV2RestBeanParams) >> performerPage
		1 * performerPage.content >> []
		0 * _
		thrown(UidNotFoundException)
	}

	void "requires UID in full request"() {
		when:
		performerV3RestReader.readFull(null)

		then:
		thrown(MissingUIDException)
	}

}
