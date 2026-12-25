package com.cezarykluczynski.stapi.etl.common.service.step.check.compare;

/**
 * From the most to the least suspicious: people edit wikis, but rarely empty them.
 */
public enum DifferenceKind {

	RECORD_REMOVED,
	LINK_LOST,
	VALUE_LOST,
	VALUE_CHANGED,
	LINK_GAINED,
	VALUE_GAINED,
	RECORD_ADDED

}
