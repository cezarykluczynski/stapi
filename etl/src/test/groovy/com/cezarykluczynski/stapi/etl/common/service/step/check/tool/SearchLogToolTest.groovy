package com.cezarykluczynski.stapi.etl.common.service.step.check.tool

import com.cezarykluczynski.stapi.etl.common.service.step.check.investigation.StepInvestigation
import spock.lang.Specification
import tools.jackson.databind.json.JsonMapper

import java.time.LocalDate

class SearchLogToolTest extends Specification {

	SearchLogTool searchLogTool = new SearchLogTool()

	void "finds lines"() {
		given:
		StepInvestigation stepInvestigation = new StepInvestigation('CREATE_MAGAZINES', 28, 43, 'CREATE_BOOKS', 'abc', '2026-12',
				LocalDate.of(2026, 12, 20), 1, 1, 1, 'passed', [], 0, [], ['INFO Trek skipped', 'WARN Oops', 'INFO Tricorder skipped'])

		expect:
		searchLogTool.run(JsonMapper.builder().build().readTree('{"pattern": "INFO .* skipped$"}'), stepInvestigation, null).normalize() ==
				'2 lines found:\nINFO Trek skipped\nINFO Tricorder skipped'
	}

}
