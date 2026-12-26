package com.cezarykluczynski.stapi.etl.common.service.step.check.difference

import org.springframework.jdbc.core.JdbcTemplate
import spock.lang.Specification

class ChangedTablesReaderTest extends Specification {

	JdbcTemplate jdbcTemplateMock
	ChangedTablesReader changedTablesReader

	void setup() {
		jdbcTemplateMock = Mock()
		changedTablesReader = new ChangedTablesReader(jdbcTemplateMock)
	}

	void "reads checksum of each table"() {
		when:
		Map<String, String> checksums = changedTablesReader.readChecksums()

		then:
		1 * jdbcTemplateMock.queryForList(_ as String, String) >> ['staff', 'movie']
		1 * jdbcTemplateMock.queryForObject({ String sql -> sql.contains('stapi."staff" t') }, String) >> '1 5'
		1 * jdbcTemplateMock.queryForObject({ String sql -> sql.contains('stapi."movie" t') }, String) >> '2 6'
		0 * _
		checksums == [staff: '1 5', movie: '2 6']
	}

	void "finds changed tables, and tables they refer to"() {
		when:
		Set<String> affected = changedTablesReader.findAffected([movies_performers: '1 5', staff: '3 9', season: '1 1'],
				[movies_performers: '2 7', staff: '3 9', season: '1 1', episode: '4 4'])

		then:
		1 * jdbcTemplateMock.queryForList(_ as String) >> [[source: 'movies_performers', target: 'movie'],
				[source: 'movies_performers', target: 'performer'], [source: 'staff', target: 'page']]
		0 * _
		affected == ['movies_performers', 'movie', 'performer', 'episode'] as Set
	}

}
