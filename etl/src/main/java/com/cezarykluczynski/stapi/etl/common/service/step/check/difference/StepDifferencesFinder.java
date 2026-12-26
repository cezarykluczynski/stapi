package com.cezarykluczynski.stapi.etl.common.service.step.check.difference;

import com.cezarykluczynski.stapi.etl.common.service.step.check.StepCheckProperties;
import com.cezarykluczynski.stapi.etl.common.service.step.check.compare.Difference;
import com.cezarykluczynski.stapi.etl.common.service.step.check.compare.PendingDifferenceClassifier;
import com.cezarykluczynski.stapi.etl.common.service.step.check.compare.SnapshotComparator;
import com.cezarykluczynski.stapi.etl.common.service.step.check.snapshot.ApiSnapshot;
import com.cezarykluczynski.stapi.etl.common.service.step.check.snapshot.ApiSnapshotReader;
import com.cezarykluczynski.stapi.etl.common.service.step.check.snapshot.EntityType;
import com.cezarykluczynski.stapi.etl.common.service.step.check.snapshot.ReleaseSnapshotProvider;
import com.cezarykluczynski.stapi.etl.configuration.job.properties.StepProperties;
import com.cezarykluczynski.stapi.etl.configuration.job.properties.StepToStepPropertiesProvider;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Compares the records of the current run with those of the release. Only types that the step could have changed are read again; after the last
 * step, all of them are.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class StepDifferencesFinder {

	private final ChangedTablesReader changedTablesReader;
	private final ReleaseSnapshotProvider releaseSnapshotProvider;
	private final ApiSnapshotReader apiSnapshotReader;
	private final SnapshotComparator snapshotComparator;
	private final PendingDifferenceClassifier pendingDifferenceClassifier;
	private final ReportedDifferences reportedDifferences;
	private final StepToStepPropertiesProvider stepToStepPropertiesProvider;
	private final StepCheckProperties stepCheckProperties;

	private Map<String, String> reportedChecksums = Map.of();

	public StepDifferences find(String stepName, String releaseVersion) {
		int stepOrder = order(stepName);
		Map<String, String> checksums = changedTablesReader.readChecksums();
		List<EntityType> entityTypes = findEntityTypes(stepName, checksums);
		log.info("Comparing records of types {} with the release.", entityTypes);
		List<Difference> differences = new ArrayList<>();
		int setAsideCount = 0;
		Integer releaseCount = null;
		for (EntityType entityType : entityTypes) {
			// one type at a time, as all records together would need a lot of memory
			ApiSnapshot release = releaseSnapshotProvider.provide(entityType, releaseVersion);
			ApiSnapshot current = apiSnapshotReader.read(stepCheckProperties.getCurrentUrl(), entityType);
			if (entityType.getCreatedByStep().equals(stepName)) {
				releaseCount = release.records().size() + (releaseCount == null ? 0 : releaseCount);
			}
			for (Difference difference : snapshotComparator.compare(release, current)) {
				if (pendingDifferenceClassifier.findPendingStep(difference, stepName).isPresent()
						|| reportedDifferences.contains(difference, stepOrder)) {
					setAsideCount++;
				} else {
					differences.add(difference);
				}
			}
		}
		log.info("Found {} new differences after step {}, and set {} aside.", differences.size(), stepName, setAsideCount);
		return new StepDifferences(differences, setAsideCount, releaseCount, checksums);
	}

	/**
	 * Sets these differences aside in the following checks. Without this call they are found again, for example because Claude was unavailable.
	 */
	public void markReported(StepDifferences stepDifferences) {
		reportedDifferences.add(stepDifferences.differences());
		reportedChecksums = stepDifferences.checksums();
	}

	private List<EntityType> findEntityTypes(String stepName, Map<String, String> checksums) {
		int stepOrder = order(stepName);
		int lastStepOrder = stepToStepPropertiesProvider.provide().values().stream().mapToInt(StepProperties::getOrder).max().orElseThrow();
		boolean all = stepOrder == lastStepOrder || reportedChecksums.isEmpty();
		Set<String> affectedTables = all ? Set.of() : changedTablesReader.findAffected(reportedChecksums, checksums);
		return Arrays.stream(EntityType.values())
				.filter(entityType -> order(entityType.getCreatedByStep()) <= stepOrder)
				// the step's own type also when it saved nothing, and its table did not change
				.filter(entityType -> all || entityType.getCreatedByStep().equals(stepName)
						|| affectedTables.contains(entityType.name().toLowerCase(Locale.ROOT)))
				.toList();
	}

	private int order(String stepName) {
		return stepToStepPropertiesProvider.provide().get(stepName).getOrder();
	}

}
