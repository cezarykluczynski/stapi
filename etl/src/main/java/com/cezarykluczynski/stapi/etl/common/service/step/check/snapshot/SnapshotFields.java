package com.cezarykluczynski.stapi.etl.common.service.step.check.snapshot;

import tools.jackson.databind.JsonNode;

import java.util.stream.Stream;

/**
 * Fields that records of all entity types share.
 */
public final class SnapshotFields {

	public static final String UID = "uid";

	private SnapshotFields() {
	}

	/**
	 * @return name or title of a record, or its uid, when it has neither, like references
	 */
	public static String nameOf(JsonNode record) {
		return Stream.of("name", "title", UID)
				.map(record::path)
				.filter(JsonNode::isString)
				.map(JsonNode::asString)
				.findFirst()
				.orElse("?");
	}

}
