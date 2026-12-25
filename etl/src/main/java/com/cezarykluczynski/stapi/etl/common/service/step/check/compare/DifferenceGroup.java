package com.cezarykluczynski.stapi.etl.common.service.step.check.compare;

import com.cezarykluczynski.stapi.etl.common.service.step.check.snapshot.EntityType;

import java.util.List;

/**
 * Differences that probably have the same cause.
 *
 * @param id short name for reports, like D1
 * @param field null when whole records were added or removed
 * @param transition old and new value of a flag, like "true -> false", null for other fields
 */
public record DifferenceGroup(String id, EntityType entityType, String field, DifferenceKind kind, String transition,
		List<Difference> differences) {

	public DifferenceGroup {
		differences = List.copyOf(differences);
	}

}
