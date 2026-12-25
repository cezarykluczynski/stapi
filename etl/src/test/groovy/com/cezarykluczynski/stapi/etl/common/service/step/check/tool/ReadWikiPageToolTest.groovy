package com.cezarykluczynski.stapi.etl.common.service.step.check.tool

import com.cezarykluczynski.stapi.etl.mediawiki.api.enums.MediaWikiSource
import spock.lang.Specification
import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper

class ReadWikiPageToolTest extends Specification {

	WikiRevisionReader wikiRevisionReaderMock = Mock()
	ReadWikiPageTool readWikiPageTool = new ReadWikiPageTool(wikiRevisionReaderMock)

	void "reads a page, while there are requests left"() {
		given:
		WikiRequestBudget wikiRequestBudget = new WikiRequestBudget(2)

		when:
		String newest = readWikiPageTool.run(input([wiki: 'MA', title: 'Trek']), null, wikiRequestBudget)
		String older = readWikiPageTool.run(input([wiki: 'MB', title: 'Trek', revision: 12]), null, wikiRequestBudget)

		then:
		1 * wikiRevisionReaderMock.readPage('Trek', 0, MediaWikiSource.MEMORY_ALPHA_EN) >> 'A'
		1 * wikiRevisionReaderMock.readPage('Trek', 12, MediaWikiSource.MEMORY_BETA_EN) >> 'B'
		0 * _
		newest == 'A'
		older == 'B'

		when:
		readWikiPageTool.run(input([wiki: 'MA', title: 'Trek']), null, wikiRequestBudget)

		then:
		0 * _
		thrown(IllegalArgumentException)
	}

	private static JsonNode input(Map<String, Object> input) {
		JsonMapper.builder().build().valueToTree(input)
	}

}
