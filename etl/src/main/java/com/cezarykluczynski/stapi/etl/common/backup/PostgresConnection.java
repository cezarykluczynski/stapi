package com.cezarykluczynski.stapi.etl.common.backup;

/**
 * Connection details for PostgreSQL command line tools ({@code pg_dump}, {@code pg_restore}).
 */
record PostgresConnection(String host, int port, String database, String username, String password, String schema) {

	@Override
	public String toString() {
		// never log the password
		return "PostgresConnection[host=" + host + ", port=" + port + ", database=" + database + ", username=" + username + ", schema="
				+ schema + "]";
	}

}
