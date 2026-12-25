package com.cezarykluczynski.stapi.etl.common.service.step.check.tool

import com.cezarykluczynski.stapi.etl.mediawiki.api.enums.MediaWikiSource
import spock.lang.Specification
import tools.jackson.databind.json.JsonMapper

import java.time.LocalDate

class ReadWikiHistoryToolTest extends Specification {

	WikiRevisionReader wikiRevisionReaderMock = Mock()
	ReadWikiHistoryTool readWikiHistoryTool = new ReadWikiHistoryTool(wikiRevisionReaderMock)

	void "reads history, which takes two requests"() {
		given:
		WikiRequestBudget wikiRequestBudget = new WikiRequestBudget(2)

		when:
		String answer = readWikiHistoryTool.run(JsonMapper.builder().build().valueToTree([wiki: 'MA', title: 'Trek', since: '2026-12-20']), null,
				wikiRequestBudget)

		then:
		1 * wikiRevisionReaderMock.readHistory('Trek', LocalDate.of(2026, 12, 20), MediaWikiSource.MEMORY_ALPHA_EN) >> 'History'
		0 * _
		answer == 'History'

		when:
		wikiRequestBudget.use()

		then:
		thrown(IllegalArgumentException)
	}

}
