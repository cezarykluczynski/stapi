package com.cezarykluczynski.stapi.etl.common.service.step.check.tool

import spock.lang.Specification
import tools.jackson.databind.json.JsonMapper

import java.time.LocalDate

class ReadCodeHistoryToolTest extends Specification {

	GitRepository gitRepositoryMock = Mock()
	ReadCodeHistoryTool readCodeHistoryTool = new ReadCodeHistoryTool(gitRepositoryMock)

	void "asks the repository"() {
		when:
		String answer = readCodeHistoryTool.run(JsonMapper.builder().build().readTree('{"since": "2026-12-20", "path": "etl"}'), null, null)

		then:
		1 * gitRepositoryMock.readHistory('etl', LocalDate.of(2026, 12, 20)) >> ['commit a', '+b']
		0 * _
		answer.normalize() == 'commit a\n+b'
	}

	void "tells that there are no commits"() {
		when:
		String answer = readCodeHistoryTool.run(JsonMapper.builder().build().readTree('{"since": "2026-12-20"}'), null, null)

		then:
		1 * gitRepositoryMock.readHistory('', LocalDate.of(2026, 12, 20)) >> []
		0 * _
		answer == 'no commits'
	}

}
