package com.cezarykluczynski.stapi.etl.common.service.step.check.tool

import spock.lang.Specification
import tools.jackson.databind.json.JsonMapper

class ReadCodeToolTest extends Specification {

	GitRepository gitRepositoryMock = Mock()
	ReadCodeTool readCodeTool = new ReadCodeTool(gitRepositoryMock)

	void "returns the requested lines, at most 500"() {
		when:
		List<String> lines = readCodeTool.run(JsonMapper.builder().build().readTree(input), null, null).readLines()

		then:
		1 * gitRepositoryMock.readFile('A.java') >> (1..800).collect { 'line ' + it }
		0 * _
		lines[0] == '800 lines in the file'
		lines[1] == first
		lines.last() == last

		where:
		input                                                | first            | last
		'{"file": "A.java"}'                                 | '1\tline 1'     | '500\tline 500'
		'{"file": "A.java", "from_line": 10, "to_line": 12}' | '10\tline 10'   | '12\tline 12'
		'{"file": "A.java", "from_line": 700}'               | '700\tline 700' | '800\tline 800'
	}

}
