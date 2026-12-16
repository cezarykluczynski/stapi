package com.cezarykluczynski.stapi.etl.common.backup;

import com.zaxxer.hikari.HikariDataSource;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import lombok.RequiredArgsConstructor;
import lombok.SneakyThrows;
import org.springframework.stereotype.Service;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.regex.Pattern;

/**
 * Plain JDBC, because JdbcTemplate beans are only created after Liquibase, and the restore has to run before it.
 */
@Service
@RequiredArgsConstructor
class PostgresSchemaInspector {

	private static final String COUNT_RELATIONS = "select count(*) from pg_catalog.pg_class c "
			+ "join pg_catalog.pg_namespace n on n.oid = c.relnamespace where n.nspname = ?";
	private static final Pattern SCHEMA_NAME = Pattern.compile("[a-z_][a-z0-9_]*");

	private final HikariDataSource hikariDataSource;

	/**
	 * @return number of tables, sequences, views and indexes in the schema; 0 also when the schema does not exist
	 */
	@SneakyThrows
	long countRelations(String schema) {
		try (Connection connection = hikariDataSource.getConnection();
				PreparedStatement preparedStatement = connection.prepareStatement(COUNT_RELATIONS)) {
			preparedStatement.setString(1, schema);
			try (ResultSet resultSet = preparedStatement.executeQuery()) {
				resultSet.next();
				return resultSet.getLong(1);
			}
		}
	}

	/**
	 * Without CASCADE, so PostgreSQL refuses to drop a schema that still has anything in it.
	 */
	@SneakyThrows
	@SuppressFBWarnings(value = "SQL_NONCONSTANT_STRING_PASSED_TO_EXECUTE", justification = "schema name is validated against a pattern")
	void dropSchemaIfEmpty(String schema) {
		if (!SCHEMA_NAME.matcher(schema).matches()) {
			throw new IllegalStateException(String.format("Schema name %s is not supported for restore.", schema));
		}
		try (Connection connection = hikariDataSource.getConnection();
				Statement statement = connection.createStatement()) {
			statement.execute("drop schema if exists " + schema);
		}
	}

}
