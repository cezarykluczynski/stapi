package com.cezarykluczynski.stapi.etl.common.service.step.check.tool

import com.cezarykluczynski.stapi.etl.common.service.step.check.StepCheckProperties
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.datasource.DriverManagerDataSource
import org.springframework.jdbc.support.rowset.SqlRowSet
import org.springframework.jdbc.support.rowset.SqlRowSetMetaData
import spock.lang.Specification

class ReadOnlyDatabaseTest extends Specification {

	void "connects read-only, with limits"() {
		given:
		ReadOnlyDatabase readOnlyDatabase = new ReadOnlyDatabase(new StepCheckProperties(database: new StepCheckProperties.Database(
				url: 'jdbc:postgresql://localhost/stapi', username: 'reader', password: 'password')))

		when:
		JdbcTemplate jdbcTemplate = readOnlyDatabase.createJdbcTemplate()

		then:
		jdbcTemplate.maxRows == 201
		jdbcTemplate.queryTimeout == 30
		((DriverManagerDataSource) jdbcTemplate.dataSource).url == 'jdbc:postgresql://localhost/stapi'
		((DriverManagerDataSource) jdbcTemplate.dataSource).connectionProperties ==
				[readOnly: 'true', readOnlyMode: 'always', user: 'reader', password: 'password']
	}

	void "writes rows as text"() {
		expect:
		ReadOnlyDatabase.toText(rowSet(2)) == 'id | title\n1 | null\n2 | null'
	}

	void "tells that there are more rows"() {
		when:
		List<String> lines = ReadOnlyDatabase.toText(rowSet(201)).readLines()

		then:
		lines.size() == 202
		lines.last() == '[more than 200 rows]'
	}

	private SqlRowSet rowSet(int rows) {
		int row = 0
		Stub(SqlRowSet) {
			getMetaData() >> Stub(SqlRowSetMetaData) {
				getColumnCount() >> 2
				getColumnLabel(1) >> 'id'
				getColumnLabel(2) >> 'title'
			}
			next() >> { row++ < rows }
			getString(1) >> { row.toString() }
			getString(2) >> null
		}
	}

}
