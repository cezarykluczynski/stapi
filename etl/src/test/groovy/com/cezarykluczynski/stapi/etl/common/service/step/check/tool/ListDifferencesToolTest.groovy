package com.cezarykluczynski.stapi.etl.common.service.step.check.tool

import com.cezarykluczynski.stapi.etl.common.service.step.check.compare.Difference
import com.cezarykluczynski.stapi.etl.common.service.step.check.compare.DifferenceGroup
import com.cezarykluczynski.stapi.etl.common.service.step.check.compare.DifferenceKind
import com.cezarykluczynski.stapi.etl.common.service.step.check.investigation.StepInvestigation
import com.cezarykluczynski.stapi.etl.common.service.step.check.snapshot.EntityType
import spock.lang.Specification
import tools.jackson.databind.json.JsonMapper

import java.time.LocalDate

class ListDifferencesToolTest extends Specification {

	JsonMapper jsonMapper = JsonMapper.builder().build()
	StepInvestigation stepInvestigation = new StepInvestigation('CREATE_MAGAZINES', 28, 43, 'CREATE_BOOKS', 'abc', '2026-12',
			LocalDate.of(2026, 12, 20), 1, 1, 1, 'passed', [
			new DifferenceGroup('D1', EntityType.MAGAZINE, null, DifferenceKind.RECORD_REMOVED, null, (1..60).collect {
				new Difference(EntityType.MAGAZINE, 'M' + it, 'Magazine ' + it, null, DifferenceKind.RECORD_REMOVED, null, null, null)
			}),
			new DifferenceGroup('D2', EntityType.MAGAZINE, 'numberOfPages', DifferenceKind.VALUE_CHANGED, null, [
					new Difference(EntityType.MAGAZINE, 'M1', 'Magazine 1', 'numberOfPages', DifferenceKind.VALUE_CHANGED, '10', '12', null)]),
			new DifferenceGroup('D3', EntityType.MAGAZINE, 'publishers', DifferenceKind.LINK_LOST, null, [
					new Difference(EntityType.MAGAZINE, 'M1', 'Magazine 1', 'publishers', DifferenceKind.LINK_LOST, 'Titan', null, 'C1')])
	], 0, [], [])
	ListDifferencesTool listDifferencesTool = new ListDifferencesTool()

	void "lists 50 records at a time"() {
		when:
		List<String> lines = run('{"group": "D1"}').readLines()

		then:
		lines.size() == 51
		lines[0] == '60 records in D1, from 0:'
		lines[1] == 'Magazine 1 (M1)'

		and:
		run('{"group": "D1", "offset": 50}').readLines().size() == 11
	}

	void "shows values and linked records"() {
		expect:
		run('{"group": "D2"}').readLines()[1] == 'Magazine 1 (M1): 10 -> 12'
		run('{"group": "D3"}').readLines()[1] == 'Magazine 1 (M1): Titan (C1) -> null'
	}

	void "refuses an unknown group"() {
		when:
		run('{"group": "D9"}')

		then:
		thrown(IllegalArgumentException)
	}

	private String run(String input) {
		listDifferencesTool.run(jsonMapper.readTree(input), stepInvestigation, null)
	}

}
