package com.cezarykluczynski.stapi.etl.common.service.step.check.snapshot;

import tools.jackson.databind.JsonNode;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * All records of one entity type, as served by the REST API, by uid.
 */
public record ApiSnapshot(EntityType entityType, Map<String, JsonNode> records) {

	public ApiSnapshot {
		records = Collections.unmodifiableMap(new LinkedHashMap<>(records));
	}

}
