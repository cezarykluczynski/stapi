package com.cezarykluczynski.stapi.etl.common.service.step.check.tool

import spock.lang.Specification
import tools.jackson.databind.json.JsonMapper

class SearchCodeToolTest extends Specification {

	GitRepository gitRepositoryMock = Mock()
	SearchCodeTool searchCodeTool = new SearchCodeTool(gitRepositoryMock)

	void "asks the repository"() {
		when:
		String answer = searchCodeTool.run(JsonMapper.builder().build().readTree('{"pattern": "a.c", "path": "etl"}'), null, null)

		then:
		1 * gitRepositoryMock.search('a.c', 'etl') >> ['A:1:abc']
		0 * _
		answer.normalize() == '1 lines found:\nA:1:abc'
	}

}
