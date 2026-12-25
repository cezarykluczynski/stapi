package com.cezarykluczynski.stapi.etl.common.service.step.check.tool;

import lombok.RequiredArgsConstructor;

/**
 * Counts the wiki requests of one investigation.
 */
@RequiredArgsConstructor
public class WikiRequestBudget {

	private final int limit;

	private int used;

	public void use() {
		if (used >= limit) {
			throw new IllegalArgumentException(String.format("All %d wiki requests of this check are used.", limit));
		}
		used++;
	}

}
