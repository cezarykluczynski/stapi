package com.cezarykluczynski.stapi.etl.common.service.step.check.compare

import com.cezarykluczynski.stapi.etl.common.service.step.check.snapshot.EntityType
import spock.lang.Specification

class DifferenceGrouperTest extends Specification {

	DifferenceGrouper differenceGrouper = new DifferenceGrouper()

	void "groups by type, field and kind, with the most suspicious first, and flags by direction"() {
		given:
		Difference added = new Difference(EntityType.STAFF, 'A', 'A', null, DifferenceKind.RECORD_ADDED, null, null, null)
		Difference toFalse1 = value(EntityType.STAFF, 'B', 'writer', 'true', 'false')
		Difference toTrue = value(EntityType.STAFF, 'C', 'writer', 'false', 'true')
		Difference toFalse2 = value(EntityType.STAFF, 'D', 'writer', 'true', 'false')
		Difference otherType = value(EntityType.PERFORMER, 'E', 'name', 'Old', 'New')
		Difference lost = new Difference(EntityType.STAFF, 'F', 'F', 'gender', DifferenceKind.VALUE_LOST, 'M', null, null)

		expect:
		differenceGrouper.group([added, toFalse1, toTrue, toFalse2, otherType, lost]) == [
				new DifferenceGroup('D1', EntityType.STAFF, 'gender', DifferenceKind.VALUE_LOST, null, [lost]),
				new DifferenceGroup('D2', EntityType.PERFORMER, 'name', DifferenceKind.VALUE_CHANGED, null, [otherType]),
				new DifferenceGroup('D3', EntityType.STAFF, 'writer', DifferenceKind.VALUE_CHANGED, 'true -> false', [toFalse1, toFalse2]),
				new DifferenceGroup('D4', EntityType.STAFF, 'writer', DifferenceKind.VALUE_CHANGED, 'false -> true', [toTrue]),
				new DifferenceGroup('D5', EntityType.STAFF, null, DifferenceKind.RECORD_ADDED, null, [added])]
	}

	void "makes no groups without differences"() {
		expect:
		differenceGrouper.group([]) == []
	}

	private static Difference value(EntityType entityType, String uid, String field, String oldValue, String newValue) {
		new Difference(entityType, uid, uid, field, DifferenceKind.VALUE_CHANGED, oldValue, newValue, null)
	}

}
