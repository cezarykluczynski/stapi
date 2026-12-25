package com.cezarykluczynski.stapi.etl.common.service.step.check.compare;

import com.cezarykluczynski.stapi.etl.common.service.step.check.snapshot.EntityType;
import com.cezarykluczynski.stapi.etl.configuration.job.properties.StepToStepPropertiesProvider;
import com.cezarykluczynski.stapi.etl.util.constant.StepName;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.Optional;

/**
 * Finds what looks lost only because the step that adds it has not run yet: links to records that a later step creates, and fields that a later
 * step fills. After the last step nothing is pending.
 */
@Service
@RequiredArgsConstructor
public class PendingDifferenceClassifier {

	private static final String SPACECRAFT_TYPE_PREFIX = "SY";
	private static final String PARENT_SERIES = "parentSeries";
	private static final String CHILD_SERIES = "childSeries";

	/**
	 * Fields completed by a later step than the one that creates both records.
	 */
	private static final Map<EntityType, Map<String, String>> COMPLETED_BY_STEP = Map.of(
			EntityType.ASTRONOMICAL_OBJECT, Map.of("location", StepName.LINK_ASTRONOMICAL_OBJECTS,
					"astronomicalObjects", StepName.LINK_ASTRONOMICAL_OBJECTS),
			EntityType.CHARACTER, Map.of("characterRelations", StepName.LINK_CHARACTERS, "performers", StepName.CREATE_MOVIES),
			EntityType.PERFORMER, Map.of("characters", StepName.CREATE_MOVIES),
			EntityType.COMIC_SERIES, Map.of(PARENT_SERIES, StepName.LINK_COMIC_SERIES, CHILD_SERIES, StepName.LINK_COMIC_SERIES),
			EntityType.BOOK_SERIES, Map.of(PARENT_SERIES, StepName.LINK_BOOK_SERIES, CHILD_SERIES, StepName.LINK_BOOK_SERIES));

	private final StepToStepPropertiesProvider stepToStepPropertiesProvider;

	/**
	 * @param finishedStep name of the step after which the difference was found
	 * @return name of the later step that is expected to remove the difference
	 */
	public Optional<String> findPendingStep(Difference difference, String finishedStep) {
		if (difference.kind() != DifferenceKind.LINK_LOST && difference.kind() != DifferenceKind.VALUE_LOST) {
			return Optional.empty();
		}
		return Optional.ofNullable(COMPLETED_BY_STEP.getOrDefault(difference.entityType(), Map.of()).get(difference.field()))
				.filter(step -> isLater(step, finishedStep))
				.or(() -> Optional.ofNullable(difference.linkedUid())
						.flatMap(PendingDifferenceClassifier::createdByStep)
						.filter(step -> isLater(step, finishedStep)));
	}

	private boolean isLater(String step, String finishedStep) {
		return order(step) > order(finishedStep);
	}

	private int order(String step) {
		return stepToStepPropertiesProvider.provide().get(step).getOrder();
	}

	private static Optional<String> createdByStep(String uid) {
		return uid.startsWith(SPACECRAFT_TYPE_PREFIX) ? Optional.of(StepName.CREATE_SPACECRAFT_TYPES)
				: EntityType.ofUid(uid).map(EntityType::getCreatedByStep);
	}

}
