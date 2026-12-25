package com.cezarykluczynski.stapi.etl.common.service.step.check.tool

import org.springframework.jdbc.BadSqlGrammarException
import spock.lang.Specification
import tools.jackson.databind.json.JsonMapper

import java.sql.SQLException

class QueryDatabaseToolTest extends Specification {

	ReadOnlyDatabase readOnlyDatabaseMock = Mock()
	QueryDatabaseTool queryDatabaseTool = new QueryDatabaseTool(readOnlyDatabaseMock)

	void "runs a select"() {
		when:
		String answer = run(sql)

		then:
		1 * readOnlyDatabaseMock.query(passedSql) >> 'Rows'
		0 * _
		answer == 'Rows'

		where:
		sql                                      | passedSql
		'select 1'                               | 'select 1'
		' SELECT 1; '                            | 'SELECT 1'
		'WITH a AS (SELECT 1) SELECT * FROM a'   | 'WITH a AS (SELECT 1) SELECT * FROM a'
	}

	void "refuses anything else"() {
		when:
		run(sql)

		then:
		0 * _
		thrown(IllegalArgumentException)

		where:
		sql << ['', 'delete from stapi.page', 'select 1; delete from stapi.page']
	}

	void "tells what is wrong with a statement"() {
		when:
		run('select * from stapi.nothing')

		then:
		1 * readOnlyDatabaseMock.query(_ as String) >> { throw new BadSqlGrammarException('query', 'select', new SQLException('does not exist')) }
		0 * _
		IllegalArgumentException exception = thrown()
		exception.message == 'does not exist'
	}

	private String run(String sql) {
		queryDatabaseTool.run(JsonMapper.builder().build().valueToTree([sql: sql]), null, null)
	}

}
