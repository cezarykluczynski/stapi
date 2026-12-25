package com.cezarykluczynski.stapi.etl.common.service.step.check.compare;

import com.cezarykluczynski.stapi.etl.common.service.step.check.snapshot.EntityType;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Groups differences by entity type, field and kind, the most suspicious kinds first.
 */
@Service
public class DifferenceGrouper {

	private static final Set<String> FLAG_VALUES = Set.of("true", "false");

	public List<DifferenceGroup> group(List<Difference> differences) {
		Map<GroupKey, List<Difference>> differencesByKey = new LinkedHashMap<>();
		differences.stream()
				.sorted(Comparator.comparing(Difference::kind).thenComparing(Difference::entityType))
				.forEach(difference -> differencesByKey.computeIfAbsent(GroupKey.of(difference), key -> new ArrayList<>()).add(difference));
		List<DifferenceGroup> differenceGroups = new ArrayList<>();
		differencesByKey.forEach((key, groupDifferences) -> differenceGroups.add(new DifferenceGroup("D" + (differenceGroups.size() + 1),
				key.entityType(), key.field(), key.kind(), key.transition(), groupDifferences)));
		return differenceGroups;
	}

	private record GroupKey(EntityType entityType, String field, DifferenceKind kind, String transition) {

		static GroupKey of(Difference difference) {
			boolean flag = difference.oldValue() != null && difference.newValue() != null
					&& FLAG_VALUES.contains(difference.oldValue()) && FLAG_VALUES.contains(difference.newValue());
			return new GroupKey(difference.entityType(), difference.field(), difference.kind(),
					flag ? difference.oldValue() + " -> " + difference.newValue() : null);
		}

	}

}
