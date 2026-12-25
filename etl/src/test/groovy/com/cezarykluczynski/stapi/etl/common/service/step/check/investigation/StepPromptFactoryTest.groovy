package com.cezarykluczynski.stapi.etl.common.service.step.check.investigation

import com.cezarykluczynski.stapi.etl.common.service.step.check.compare.Difference
import com.cezarykluczynski.stapi.etl.common.service.step.check.compare.DifferenceGroup
import com.cezarykluczynski.stapi.etl.common.service.step.check.compare.DifferenceKind
import com.cezarykluczynski.stapi.etl.common.service.step.check.snapshot.EntityType
import spock.lang.Specification

import java.time.LocalDate

class StepPromptFactoryTest extends Specification {

	StepPromptFactory stepPromptFactory = new StepPromptFactory()

	void "describes the step"() {
		given:
		List<Difference> removed = (1..6).collect {
			new Difference(EntityType.MAGAZINE, 'M' + it, 'Magazine ' + it, null, DifferenceKind.RECORD_REMOVED, null, null, null)
		}
		Difference flag = new Difference(EntityType.MAGAZINE, 'M7', 'Magazine 7', 'numberOfPages', DifferenceKind.VALUE_LOST, '1' * 300, null, null)

		when:
		String prompt = stepPromptFactory.create(new StepInvestigation('CREATE_MAGAZINES', 28, 43, 'CREATE_BOOKS', 'abc', '2026-12',
				LocalDate.of(2026, 12, 20), 556, 550, 556, 'passed', [
				new DifferenceGroup('D1', EntityType.MAGAZINE, null, DifferenceKind.RECORD_REMOVED, null, removed),
				new DifferenceGroup('D2', EntityType.MAGAZINE, 'numberOfPages', DifferenceKind.VALUE_LOST, null, [flag])
		], 12, [new StepInvestigation.LogMessage('L1', 'WARN', 3, 0, 'Oops')], []), 'https://stapi.co')

		then:
		prompt.normalize() == """\
			|Step 28 of 43: CREATE_MAGAZINES
			|Compared with: https://stapi.co, version 2026-12, data from 2026-12-20
			|Code: commit abc
			|Steps run in this process so far: CREATE_BOOKS to CREATE_MAGAZINES
			|
			|Pages read: 556
			|Records saved: 550 (release: 556)
			|Validation: passed
			|
			|DIFFERENCES
			|D1  MAGAZINE: RECORD_REMOVED, 6 records
			|    Magazine 1
			|    Magazine 2
			|    Magazine 3
			|    Magazine 4
			|    Magazine 5
			|D2  MAGAZINE, numberOfPages: VALUE_LOST, 1 records
			|    Magazine 7: ${'1' * 197}... -> empty
			|
			|SET ASIDE
			|12 differences, made by later steps or already reported by the checks of earlier ones
			|
			|NEW LOG MESSAGES
			|L1  WARN, 3 times (previous run: 0): Oops
			|
			|Investigate this step and submit the report.""".stripMargin()
	}

	void "says when there is nothing"() {
		when:
		String prompt = stepPromptFactory.create(new StepInvestigation('LINK_ASTRONOMICAL_OBJECTS', 9, 43, 'CREATE_BOOKS', 'abc', '2026-12',
				LocalDate.of(2026, 12, 20), 1, 1, null, 'passed', [], 0, [], []), 'https://stapi.co')

		then:
		prompt.contains('(release: does not apply)')
		prompt.normalize().contains('DIFFERENCES\nnone\n')
		prompt.normalize().contains('NEW LOG MESSAGES\nnone\n')
	}

}
