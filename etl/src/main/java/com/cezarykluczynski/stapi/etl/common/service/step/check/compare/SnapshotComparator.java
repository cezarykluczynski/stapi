package com.cezarykluczynski.stapi.etl.common.service.step.check.compare;

import com.cezarykluczynski.stapi.etl.common.service.step.check.snapshot.ApiSnapshot;
import com.cezarykluczynski.stapi.etl.common.service.step.check.snapshot.EntityType;
import com.cezarykluczynski.stapi.etl.common.service.step.check.snapshot.SnapshotFields;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Compares all fields of all records of one entity type. A nested object with a uid is a link: only its uid is compared, because differences in
 * the linked record are found where that record is compared. The order of lists does not matter.
 */
@Service
public class SnapshotComparator {

	public List<Difference> compare(ApiSnapshot release, ApiSnapshot current) {
		EntityType entityType = release.entityType();
		if (entityType != current.entityType()) {
			throw new IllegalArgumentException(String.format("Cannot compare %s with %s.", entityType, current.entityType()));
		}
		List<Difference> differences = new ArrayList<>();
		release.records().forEach((uid, oldRecord) -> {
			JsonNode newRecord = current.records().get(uid);
			if (newRecord == null) {
				differences.add(Difference.ofRecord(comparedRecord(entityType, uid, oldRecord), DifferenceKind.RECORD_REMOVED));
			} else {
				differences.addAll(compareFields(comparedRecord(entityType, uid, newRecord), oldRecord, newRecord));
			}
		});
		current.records().forEach((uid, newRecord) -> {
			if (!release.records().containsKey(uid)) {
				differences.add(Difference.ofRecord(comparedRecord(entityType, uid, newRecord), DifferenceKind.RECORD_ADDED));
			}
		});
		return differences;
	}

	private static Difference.ComparedRecord comparedRecord(EntityType entityType, String uid, JsonNode record) {
		return new Difference.ComparedRecord(entityType, uid, SnapshotFields.nameOf(record));
	}

	private static List<Difference> compareFields(Difference.ComparedRecord comparedRecord, JsonNode oldRecord, JsonNode newRecord) {
		List<Difference> differences = new ArrayList<>();
		Set<String> fields = new LinkedHashSet<>(oldRecord.propertyNames());
		fields.addAll(newRecord.propertyNames());
		for (String field : fields) {
			JsonNode oldNode = oldRecord.path(field);
			JsonNode newNode = newRecord.path(field);
			if (oldNode.isContainer() || newNode.isContainer()) {
				differences.addAll(compareElements(comparedRecord, field, elements(oldNode), elements(newNode)));
			} else if (!Objects.equals(describe(oldNode), describe(newNode))) {
				differences.add(Difference.ofValue(comparedRecord, field, describe(oldNode), describe(newNode)));
			}
		}
		return differences;
	}

	private static List<Difference> compareElements(Difference.ComparedRecord comparedRecord, String field, Map<String, JsonNode> oldElements,
			Map<String, JsonNode> newElements) {
		List<Difference> differences = new ArrayList<>();
		oldElements.forEach((key, element) -> {
			if (!newElements.containsKey(key)) {
				differences.add(isLink(element) ? Difference.ofLostLink(comparedRecord, field, describe(element), key)
						: Difference.ofValue(comparedRecord, field, describe(element), null));
			}
		});
		newElements.forEach((key, element) -> {
			if (!oldElements.containsKey(key)) {
				differences.add(isLink(element) ? Difference.ofGainedLink(comparedRecord, field, describe(element), key)
						: Difference.ofValue(comparedRecord, field, null, describe(element)));
			}
		});
		return differences;
	}

	private static Map<String, JsonNode> elements(JsonNode node) {
		Map<String, JsonNode> elements = new LinkedHashMap<>();
		if (node.isArray()) {
			node.forEach(element -> elements.put(key(element), element));
		} else if (!isEmpty(node)) {
			elements.put(key(node), node);
		}
		return elements;
	}

	private static boolean isEmpty(JsonNode node) {
		return node.isMissingNode() || node.isNull();
	}

	private static boolean isLink(JsonNode node) {
		return node.path(SnapshotFields.UID).isString();
	}

	/**
	 * Identifies an element of a list: links by uid, and other objects by all their values, in which links are again only uids.
	 */
	private static String key(JsonNode node) {
		if (isLink(node)) {
			return node.path(SnapshotFields.UID).asString();
		}
		return node.isObject() ? node.properties().stream()
				.map(property -> property.getKey() + "=" + key(property.getValue()))
				.sorted()
				.collect(Collectors.joining(";")) : node.toString();
	}

	private static String describe(JsonNode node) {
		if (isEmpty(node)) {
			return null;
		}
		if (isLink(node)) {
			return SnapshotFields.nameOf(node);
		}
		return node.isObject() ? node.properties().stream()
				.map(property -> property.getKey() + ": " + describe(property.getValue()))
				.collect(Collectors.joining(", ")) : node.asString(node.toString());
	}

}
