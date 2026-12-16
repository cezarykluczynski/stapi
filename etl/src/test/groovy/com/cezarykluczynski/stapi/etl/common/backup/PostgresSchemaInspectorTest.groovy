package com.cezarykluczynski.stapi.etl.common.backup

import com.zaxxer.hikari.HikariDataSource
import spock.lang.Specification

import java.sql.Connection
import java.sql.PreparedStatement
import java.sql.ResultSet
import java.sql.Statement

// the class under test is a thin JDBC wrapper, so the JDBC types are mocked
@SuppressWarnings(['JdbcConnectionReference', 'JdbcStatementReference', 'JdbcResultSetReference'])
class PostgresSchemaInspectorTest extends Specification {

	HikariDataSource hikariDataSourceMock
	Connection connectionMock
	PostgresSchemaInspector postgresSchemaInspector

	void setup() {
		hikariDataSourceMock = Mock()
		connectionMock = Mock()
		postgresSchemaInspector = new PostgresSchemaInspector(hikariDataSourceMock)
	}

	void "counts relations in schema"() {
		given:
		PreparedStatement preparedStatementMock = Mock()
		ResultSet resultSetMock = Mock()

		when:
		long count = postgresSchemaInspector.countRelations('stapi')

		then:
		1 * hikariDataSourceMock.connection >> connectionMock
		1 * connectionMock.prepareStatement(_ as String) >> { String sql ->
			assert sql.contains('pg_catalog.pg_class')
			preparedStatementMock
		}
		1 * preparedStatementMock.setString(1, 'stapi')
		1 * preparedStatementMock.executeQuery() >> resultSetMock
		1 * resultSetMock.next() >> true
		1 * resultSetMock.getLong(1) >> 42L
		1 * resultSetMock.close()
		1 * preparedStatementMock.close()
		1 * connectionMock.close()
		0 * _
		count == 42L
	}

	void "drops schema without cascade"() {
		given:
		Statement statementMock = Mock()

		when:
		postgresSchemaInspector.dropSchemaIfEmpty('stapi')

		then:
		1 * hikariDataSourceMock.connection >> connectionMock
		1 * connectionMock.createStatement() >> statementMock
		1 * statementMock.execute('drop schema if exists stapi')
		1 * statementMock.close()
		1 * connectionMock.close()
		0 * _
	}

	void "refuses to drop schema with unexpected name"() {
		when:
		postgresSchemaInspector.dropSchemaIfEmpty('stapi; drop table x')

		then:
		0 * _
		thrown(IllegalStateException)
	}

}
