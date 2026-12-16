package com.cezarykluczynski.stapi.etl.common.backup;

import com.zaxxer.hikari.HikariDataSource;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.Strings;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
class PostgresConnectionProvider {

	private static final String JDBC_URL_PREFIX = "jdbc:postgresql://";
	private static final int DEFAULT_PORT = 5432;
	private static final String DEFAULT_SCHEMA = "stapi";

	private final HikariDataSource hikariDataSource;

	Optional<PostgresConnection> provide() {
		final String jdbcUrl = hikariDataSource.getJdbcUrl();
		final URI uri = parse(jdbcUrl);
		final String database = uri == null ? null : StringUtils.strip(uri.getPath(), "/");
		if (StringUtils.isBlank(database) || StringUtils.isBlank(uri.getHost())) {
			// the query part is not logged, because it can contain a password
			log.error("JDBC URL {} could not be parsed into host, port and database.", StringUtils.substringBefore(jdbcUrl, "?"));
			return Optional.empty();
		}
		final String host = Strings.CS.removeEnd(Strings.CS.removeStart(uri.getHost(), "["), "]");
		final int port = uri.getPort() > 0 ? uri.getPort() : DEFAULT_PORT;
		final String schema = StringUtils.defaultIfBlank(hikariDataSource.getSchema(), DEFAULT_SCHEMA);
		return Optional.of(new PostgresConnection(host, port, database, hikariDataSource.getUsername(), hikariDataSource.getPassword(), schema));
	}

	private static URI parse(String jdbcUrl) {
		if (jdbcUrl == null || !jdbcUrl.startsWith(JDBC_URL_PREFIX)) {
			return null;
		}
		try {
			return URI.create(jdbcUrl.substring("jdbc:".length()));
		} catch (IllegalArgumentException e) {
			return null;
		}
	}

}
