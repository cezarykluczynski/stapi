package com.cezarykluczynski.stapi.etl.common.service.step.check.snapshot

import com.cezarykluczynski.stapi.etl.util.constant.StepName
import spock.lang.Specification
import spock.lang.Unroll

class EntityTypeTest extends Specification {

	@Unroll('finds #entityType by uid #uid')
	void "finds entity type by uid"() {
		expect:
		EntityType.ofUid(uid) == Optional.ofNullable(entityType)

		where:
		uid              | entityType
		'STMA0000000001' | EntityType.STAFF
		'CHMA0000000001' | EntityType.CHARACTER
		'TC000000017301' | EntityType.TRADING_CARD
		'TCD00000749653' | EntityType.TRADING_CARD_DECK
		'TCS00000025031' | EntityType.TRADING_CARD_SET
		'SYMA0000000001' | null
		'ISBN0671000000' | null
	}

	void "has entity types in the order of steps, with unique prefixes and names"() {
		given:
		List<EntityType> entityTypes = EntityType.values().toList()

		expect:
		entityTypes*.uidPrefix.toUnique().size() == entityTypes.size()
		entityTypes*.apiName.toUnique().size() == entityTypes.size()
		entityTypes.first().createdByStep == StepName.CREATE_COMPANIES
		entityTypes.last().createdByStep == StepName.CREATE_MEDICAL_CONDITIONS
	}

}
