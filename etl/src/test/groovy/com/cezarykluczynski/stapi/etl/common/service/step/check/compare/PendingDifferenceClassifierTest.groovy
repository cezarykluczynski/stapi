package com.cezarykluczynski.stapi.etl.common.service.step.check.compare

import com.cezarykluczynski.stapi.etl.common.service.step.check.snapshot.EntityType
import com.cezarykluczynski.stapi.etl.configuration.job.properties.StepProperties
import com.cezarykluczynski.stapi.etl.configuration.job.properties.StepToStepPropertiesProvider
import com.cezarykluczynski.stapi.etl.util.constant.StepName
import spock.lang.Specification
import spock.lang.Unroll

class PendingDifferenceClassifierTest extends Specification {

	static final String SPACECRAFT_TYPES = StepName.CREATE_SPACECRAFT_TYPES
	static final List<String> STEPS = [StepName.CREATE_PERFORMERS, StepName.CREATE_STAFF, StepName.CREATE_CHARACTERS, StepName.LINK_CHARACTERS,
			StepName.CREATE_EPISODES, StepName.CREATE_MOVIES, SPACECRAFT_TYPES]

	PendingDifferenceClassifier pendingDifferenceClassifier

	void setup() {
		StepToStepPropertiesProvider stepToStepPropertiesProviderStub = Stub()
		stepToStepPropertiesProviderStub.provide() >> STEPS.withIndex().collectEntries { step, index -> [step, new StepProperties(order: index)] }
		pendingDifferenceClassifier = new PendingDifferenceClassifier(stepToStepPropertiesProviderStub)
	}

	@Unroll('after #finishedStep, #kind of #entityType #field to #linkedUid is pending until #pendingStep')
	void "finds step that will remove a difference"() {
		expect:
		pendingDifferenceClassifier.findPendingStep(new Difference(entityType, 'A', 'A', field, kind, null, null, linkedUid), finishedStep) ==
				Optional.ofNullable(pendingStep)

		where:
		entityType           | field                | kind                          | linkedUid | finishedStep               | pendingStep
		EntityType.STAFF     | 'episodes'           | DifferenceKind.LINK_LOST      | 'EPMA1'   | StepName.CREATE_STAFF      | StepName.CREATE_EPISODES
		EntityType.STAFF     | 'episodes'           | DifferenceKind.LINK_LOST      | 'EPMA1'   | StepName.CREATE_EPISODES   | null
		EntityType.STAFF     | 'episodes'           | DifferenceKind.LINK_GAINED    | 'EPMA1'   | StepName.CREATE_STAFF      | null
		EntityType.STAFF     | 'gender'             | DifferenceKind.VALUE_LOST     | null      | StepName.CREATE_STAFF      | null
		EntityType.STAFF     | null                 | DifferenceKind.RECORD_REMOVED | null      | StepName.CREATE_STAFF      | null
		EntityType.PERFORMER | 'characters'         | DifferenceKind.LINK_LOST      | 'CHMA1'   | StepName.CREATE_PERFORMERS | StepName.CREATE_MOVIES
		EntityType.PERFORMER | 'characters'         | DifferenceKind.LINK_LOST      | 'CHMA1'   | StepName.CREATE_EPISODES   | StepName.CREATE_MOVIES
		EntityType.PERFORMER | 'characters'         | DifferenceKind.LINK_LOST      | 'CHMA1'   | StepName.CREATE_MOVIES     | null
		EntityType.CHARACTER | 'characterRelations' | DifferenceKind.VALUE_LOST     | null      | StepName.CREATE_CHARACTERS | StepName.LINK_CHARACTERS
		EntityType.CHARACTER | 'characterRelations' | DifferenceKind.VALUE_LOST     | null      | StepName.LINK_CHARACTERS   | null
		EntityType.CHARACTER | 'other'              | DifferenceKind.LINK_LOST      | 'SYMA1'   | StepName.CREATE_MOVIES     | SPACECRAFT_TYPES
		EntityType.CHARACTER | 'other'              | DifferenceKind.LINK_LOST      | 'ISBN1'   | StepName.CREATE_STAFF      | null
	}

}
