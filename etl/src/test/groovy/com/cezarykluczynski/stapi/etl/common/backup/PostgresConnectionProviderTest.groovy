package com.cezarykluczynski.stapi.etl.common.backup

import com.zaxxer.hikari.HikariDataSource
import spock.lang.Specification
import spock.lang.Unroll

class PostgresConnectionProviderTest extends Specification {

	static final String USERNAME = 'USERNAME'
	static final String PASSWORD = 'PASSWORD'

	HikariDataSource hikariDataSourceMock

	PostgresConnectionProvider postgresConnectionProvider

	void setup() {
		hikariDataSourceMock = Mock()
		postgresConnectionProvider = new PostgresConnectionProvider(hikariDataSourceMock)
	}

	@Unroll('when #jdbcUrl is given, host #host, port #port and database #database are provided')
	void "provides connection from JDBC URL and data source"() {
		when:
		Optional<PostgresConnection> connectionOptional = postgresConnectionProvider.provide()

		then:
		1 * hikariDataSourceMock.jdbcUrl >> jdbcUrl
		1 * hikariDataSourceMock.schema >> schema
		1 * hikariDataSourceMock.username >> USERNAME
		1 * hikariDataSourceMock.password >> PASSWORD
		0 * _
		connectionOptional.get() == new PostgresConnection(host, port, database, USERNAME, PASSWORD, expectedSchema)

		where:
		jdbcUrl                                             | schema  | host          | port | database | expectedSchema
		'jdbc:postgresql://localhost:5435/stapi'            | 'stapi' | 'localhost'   | 5435 | 'stapi'  | 'stapi'
		'jdbc:postgresql://localhost/stapi'                 | null    | 'localhost'   | 5432 | 'stapi'  | 'stapi'
		'jdbc:postgresql://db.internal:6000/other?ssl=true' | 'other' | 'db.internal' | 6000 | 'other'  | 'other'
		'jdbc:postgresql://[::1]:5432/stapi'                | ''      | '::1'         | 5432 | 'stapi'  | 'stapi'
	}

	@Unroll('when #jdbcUrl is given, nothing is provided')
	void "provides nothing when JDBC URL cannot be parsed"() {
		when:
		Optional<PostgresConnection> connectionOptional = postgresConnectionProvider.provide()

		then:
		1 * hikariDataSourceMock.jdbcUrl >> jdbcUrl
		0 * _
		connectionOptional.empty

		where:
		jdbcUrl << [null, 'http://stapi.co/', 'jdbc:postgresql:stapi', 'jdbc:postgresql://localhost/', 'jdbc:postgresql://host1:5432,host2:5432/stapi',
				'jdbc:postgresql://local host/stapi']
	}

	void "does not show the password in toString"() {
		expect:
		!new PostgresConnection('localhost', 5432, 'stapi', USERNAME, PASSWORD, 'stapi').toString().contains(PASSWORD)
	}

}
