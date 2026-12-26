package com.cezarykluczynski.stapi.etl.common.service.step.check.difference

import com.cezarykluczynski.stapi.etl.common.service.step.check.StepCheckProperties
import com.cezarykluczynski.stapi.etl.common.service.step.check.compare.Difference
import com.cezarykluczynski.stapi.etl.common.service.step.check.compare.DifferenceKind
import com.cezarykluczynski.stapi.etl.common.service.step.check.compare.PendingDifferenceClassifier
import com.cezarykluczynski.stapi.etl.common.service.step.check.compare.SnapshotComparator
import com.cezarykluczynski.stapi.etl.common.service.step.check.snapshot.ApiSnapshot
import com.cezarykluczynski.stapi.etl.common.service.step.check.snapshot.ApiSnapshotReader
import com.cezarykluczynski.stapi.etl.common.service.step.check.snapshot.EntityType
import com.cezarykluczynski.stapi.etl.common.service.step.check.snapshot.ReleaseSnapshotProvider
import com.cezarykluczynski.stapi.etl.configuration.job.properties.StepProperties
import com.cezarykluczynski.stapi.etl.configuration.job.properties.StepToStepPropertiesProvider
import com.cezarykluczynski.stapi.etl.util.constant.StepName
import spock.lang.Specification
import tools.jackson.databind.node.JsonNodeFactory

class StepDifferencesFinderTest extends Specification {

	static final String VERSION = '2026-12'
	static final String CURRENT_URL = 'http://localhost:8686'
	static final Map<String, String> CHECKSUMS = [company: '1 1']
	static final Map<String, String> LATER_CHECKSUMS = [company: '1 1', season: '2 2']

	ChangedTablesReader changedTablesReaderMock
	ReleaseSnapshotProvider releaseSnapshotProviderMock
	ApiSnapshotReader apiSnapshotReaderMock
	SnapshotComparator snapshotComparatorMock
	PendingDifferenceClassifier pendingDifferenceClassifierMock
	ReportedDifferences reportedDifferencesMock
	StepToStepPropertiesProvider stepToStepPropertiesProviderStub
	StepDifferencesFinder stepDifferencesFinder

	void setup() {
		changedTablesReaderMock = Mock()
		releaseSnapshotProviderMock = Mock()
		apiSnapshotReaderMock = Mock()
		snapshotComparatorMock = Mock()
		pendingDifferenceClassifierMock = Mock()
		reportedDifferencesMock = Mock()
		Map<String, StepProperties> steps = EntityType.values()*.createdByStep.unique()
				.withIndex(1).collectEntries { String stepName, int order -> [stepName, new StepProperties(order: order)] }
		stepToStepPropertiesProviderStub = Stub(StepToStepPropertiesProvider) {
			provide() >> steps
		}
		stepDifferencesFinder = new StepDifferencesFinder(changedTablesReaderMock, releaseSnapshotProviderMock, apiSnapshotReaderMock,
				snapshotComparatorMock, pendingDifferenceClassifierMock, reportedDifferencesMock, stepToStepPropertiesProviderStub,
				new StepCheckProperties(currentUrl: CURRENT_URL))
	}

	void "compares all types that exist so far in the first check, and sets aside what is pending or reported"() {
		given:
		Difference newDifference = difference('1')
		Difference pendingDifference = difference('2')
		Difference reportedDifference = difference('3')
		ApiSnapshot companies = snapshot(EntityType.COMPANY, 3)
		ApiSnapshot series = snapshot(EntityType.SERIES, 2)

		when:
		StepDifferences stepDifferences = stepDifferencesFinder.find(StepName.CREATE_SERIES, VERSION)

		then:
		1 * changedTablesReaderMock.readChecksums() >> CHECKSUMS
		1 * releaseSnapshotProviderMock.provide(EntityType.COMPANY, VERSION) >> companies
		1 * apiSnapshotReaderMock.read(CURRENT_URL, EntityType.COMPANY) >> companies
		1 * snapshotComparatorMock.compare(companies, companies) >> [newDifference, pendingDifference]
		1 * releaseSnapshotProviderMock.provide(EntityType.SERIES, VERSION) >> series
		1 * apiSnapshotReaderMock.read(CURRENT_URL, EntityType.SERIES) >> series
		1 * snapshotComparatorMock.compare(series, series) >> [reportedDifference]
		1 * pendingDifferenceClassifierMock.findPendingStep(newDifference, StepName.CREATE_SERIES) >> Optional.empty()
		1 * pendingDifferenceClassifierMock.findPendingStep(pendingDifference, StepName.CREATE_SERIES) >> Optional.of(StepName.CREATE_SEASONS)
		1 * pendingDifferenceClassifierMock.findPendingStep(reportedDifference, StepName.CREATE_SERIES) >> Optional.empty()
		1 * reportedDifferencesMock.contains(newDifference, 2) >> false
		1 * reportedDifferencesMock.contains(reportedDifference, 2) >> true
		0 * _
		stepDifferences == new StepDifferences([newDifference], 2, 2, CHECKSUMS)
	}

	void "after a reported check, compares only affected types and the type of the step"() {
		given:
		stepDifferencesFinder.markReported(new StepDifferences([], 0, null, CHECKSUMS))

		when:
		stepDifferencesFinder.find(StepName.CREATE_SEASONS, VERSION)

		then:
		1 * changedTablesReaderMock.readChecksums() >> LATER_CHECKSUMS
		1 * changedTablesReaderMock.findAffected(CHECKSUMS, LATER_CHECKSUMS) >> (['season', 'series', 'staff'] as Set)
		[EntityType.SERIES, EntityType.SEASON].each {
			1 * releaseSnapshotProviderMock.provide(it, VERSION) >> snapshot(it, 1)
			1 * apiSnapshotReaderMock.read(CURRENT_URL, it) >> snapshot(it, 1)
		}
		2 * snapshotComparatorMock.compare(_, _) >> []
		0 * _
	}

	void "compares all types after the last step"() {
		given:
		stepDifferencesFinder.markReported(new StepDifferences([], 0, null, CHECKSUMS))

		when:
		stepDifferencesFinder.find(StepName.CREATE_MEDICAL_CONDITIONS, VERSION)

		then:
		1 * changedTablesReaderMock.readChecksums() >> LATER_CHECKSUMS
		EntityType.values().length * releaseSnapshotProviderMock.provide(_ as EntityType, VERSION) >> snapshot(EntityType.COMPANY, 1)
		EntityType.values().length * apiSnapshotReaderMock.read(CURRENT_URL, _ as EntityType) >> snapshot(EntityType.COMPANY, 1)
		EntityType.values().length * snapshotComparatorMock.compare(_, _) >> []
		0 * _
	}

	void "marks differences as reported"() {
		given:
		StepDifferences stepDifferences = new StepDifferences([difference('1')], 0, null, CHECKSUMS)

		when:
		stepDifferencesFinder.markReported(stepDifferences)

		then:
		1 * reportedDifferencesMock.add(stepDifferences.differences())
		0 * _
	}

	private static ApiSnapshot snapshot(EntityType entityType, int size) {
		new ApiSnapshot(entityType, (1..size).collectEntries { [it.toString(), JsonNodeFactory.instance.objectNode()] })
	}

	private static Difference difference(String uid) {
		new Difference(EntityType.COMPANY, uid, 'Name', 'field', DifferenceKind.VALUE_LOST, 'old', null, null)
	}

}
