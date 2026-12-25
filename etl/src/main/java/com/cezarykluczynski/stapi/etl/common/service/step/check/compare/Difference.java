package com.cezarykluczynski.stapi.etl.common.service.step.check.compare;

import com.cezarykluczynski.stapi.etl.common.service.step.check.snapshot.EntityType;

/**
 * One difference between the release and the current run.
 *
 * @param uid record that differs
 * @param name name or title of that record
 * @param field null when the whole record was added or removed
 * @param oldValue value in the release, null when there was none; for a link, the name of the linked record
 * @param newValue value in the current run, null when there is none; for a link, the name of the linked record
 * @param linkedUid uid of the linked record, null when the difference is not a link
 */
public record Difference(EntityType entityType, String uid, String name, String field, DifferenceKind kind, String oldValue, String newValue,
		String linkedUid) {

	static Difference ofRecord(ComparedRecord comparedRecord, DifferenceKind kind) {
		return new Difference(comparedRecord.entityType(), comparedRecord.uid(), comparedRecord.name(), null, kind, null, null, null);
	}

	static Difference ofValue(ComparedRecord comparedRecord, String field, String oldValue, String newValue) {
		DifferenceKind kind = DifferenceKind.VALUE_CHANGED;
		if (oldValue == null) {
			kind = DifferenceKind.VALUE_GAINED;
		} else if (newValue == null) {
			kind = DifferenceKind.VALUE_LOST;
		}
		return new Difference(comparedRecord.entityType(), comparedRecord.uid(), comparedRecord.name(), field, kind, oldValue, newValue, null);
	}

	static Difference ofLostLink(ComparedRecord comparedRecord, String field, String linkedName, String linkedUid) {
		return new Difference(comparedRecord.entityType(), comparedRecord.uid(), comparedRecord.name(), field, DifferenceKind.LINK_LOST, linkedName,
				null, linkedUid);
	}

	static Difference ofGainedLink(ComparedRecord comparedRecord, String field, String linkedName, String linkedUid) {
		return new Difference(comparedRecord.entityType(), comparedRecord.uid(), comparedRecord.name(), field, DifferenceKind.LINK_GAINED, null,
				linkedName, linkedUid);
	}

	/**
	 * The record in which a difference was found.
	 */
	record ComparedRecord(EntityType entityType, String uid, String name) {
	}

}
