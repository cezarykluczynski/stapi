package com.cezarykluczynski.stapi.etl.common.service.step.check.compare

import com.cezarykluczynski.stapi.etl.common.service.step.check.snapshot.ApiSnapshot
import com.cezarykluczynski.stapi.etl.common.service.step.check.snapshot.EntityType
import spock.lang.Specification
import spock.lang.Unroll
import tools.jackson.databind.json.JsonMapper

class SnapshotComparatorTest extends Specification {

	SnapshotComparator snapshotComparator = new SnapshotComparator()

	void "finds added and removed records"() {
		expect:
		snapshotComparator.compare(snapshot(A: '{"name": "Kirk"}'), snapshot(B: '{"title": "Spock"}')) == [
				new Difference(EntityType.CHARACTER, 'A', 'Kirk', null, DifferenceKind.RECORD_REMOVED, null, null, null),
				new Difference(EntityType.CHARACTER, 'B', 'Spock', null, DifferenceKind.RECORD_ADDED, null, null, null)]
	}

	@Unroll('#oldValue and #newValue differ as #kind')
	void "compares values"() {
		when:
		List<Difference> differences = snapshotComparator.compare(snapshot(A: """{"name": "Kirk"$oldValue}"""),
				snapshot(A: """{"name": "Kirk"$newValue}"""))

		then:
		differences == (kind == null ? [] : [new Difference(EntityType.CHARACTER, 'A', 'Kirk', 'f', kind, oldText, newText, null)])

		where:
		oldValue                          | newValue                          | kind                         | oldText          | newText
		', "f": 1'                        | ', "f": 1'                        | null                         | null             | null
		', "f": null'                     | ''                                | null                         | null             | null
		', "f": []'                       | ', "f": null'                     | null                         | null             | null
		', "f": false'                    | ', "f": true'                     | DifferenceKind.VALUE_CHANGED | 'false'          | 'true'
		', "f": "M"'                      | ', "f": null'                     | DifferenceKind.VALUE_LOST    | 'M'              | null
		''                                | ', "f": 2233'                     | DifferenceKind.VALUE_GAINED  | null             | '2233'
		', "f": ["a", "b"]'               | ', "f": ["b", "a"]'               | null                         | null             | null
		', "f": ["a", "b"]'               | ', "f": ["b"]'                    | DifferenceKind.VALUE_LOST    | 'a'              | null
		', "f": [{"p": "tie", "n": 1.5}]' | ', "f": [{"n": 1.5, "p": "tie"}]' | null                         | null             | null
		', "f": []'                       | ', "f": [{"p": "tie", "n": 1.5}]' | DifferenceKind.VALUE_GAINED  | null             | 'p: tie, n: 1.5'
	}

	void "compares links by uid only"() {
		when:
		List<Difference> differences = snapshotComparator.compare(
				snapshot(A: '{"name": "Kirk", "ship": {"uid": "S1", "name": "Enterprise"}, "titles": [{"uid": "T1", "name": "Captain", "mirror": false}]}'),
				snapshot(A: '{"name": "Kirk", "ship": {"uid": "S2", "name": "Defiant"}, "titles": [{"uid": "T1", "name": "Cpt.", "mirror": true}]}'))

		then:
		differences == [
				new Difference(EntityType.CHARACTER, 'A', 'Kirk', 'ship', DifferenceKind.LINK_LOST, 'Enterprise', null, 'S1'),
				new Difference(EntityType.CHARACTER, 'A', 'Kirk', 'ship', DifferenceKind.LINK_GAINED, null, 'Defiant', 'S2')]
	}

	void "ignores renamed records linked from nested values"() {
		expect:
		snapshotComparator.compare(snapshot(A: '{"name": "Kirk", "relations": [{"type": "Son", "source": {"uid": "G", "name": "George"}}]}'),
				snapshot(A: '{"name": "Kirk", "relations": [{"type": "Son", "source": {"uid": "G", "name": "George Kirk"}}]}')) == []
	}

	void "does not compare different entity types"() {
		when:
		snapshotComparator.compare(new ApiSnapshot(EntityType.STAFF, [:]), new ApiSnapshot(EntityType.MOVIE, [:]))

		then:
		thrown(IllegalArgumentException)
	}

	private static ApiSnapshot snapshot(Map<String, String> records) {
		new ApiSnapshot(EntityType.CHARACTER, records.collectEntries { uid, json -> [uid, JsonMapper.builder().build().readTree(json)] })
	}

}
