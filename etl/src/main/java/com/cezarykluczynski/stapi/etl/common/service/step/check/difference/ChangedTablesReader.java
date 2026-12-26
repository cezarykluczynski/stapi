package com.cezarykluczynski.stapi.etl.common.service.step.check.difference;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Finds out which tables a step changed, from a checksum of all rows of each table. That takes about a second for the whole database.
 */
@Service
@RequiredArgsConstructor
public class ChangedTablesReader {

	private static final String TABLES = """
			SELECT tablename FROM pg_tables
			WHERE schemaname = 'stapi' AND tablename NOT LIKE 'batch%' AND tablename NOT LIKE 'databasechangelog%'""";

	private static final String CHECKSUM = """
			SELECT count(*) || ' ' || coalesce(sum(hashtextextended(t::text, 0)), 0) FROM stapi."%s" t""";

	private static final String REFERENCES = """
			SELECT source.relname AS source, target.relname AS target
			FROM pg_constraint
			JOIN pg_class source ON source.oid = conrelid
			JOIN pg_class target ON target.oid = confrelid
			WHERE contype = 'f' AND connamespace = 'stapi'::regnamespace""";

	private final JdbcTemplate jdbcTemplate;

	/**
	 * @return checksums by table name
	 */
	public Map<String, String> readChecksums() {
		Map<String, String> checksums = new HashMap<>();
		List<String> tables = jdbcTemplate.queryForList(TABLES, String.class);
		tables.forEach(table -> checksums.put(table, jdbcTemplate.queryForObject(String.format(CHECKSUM, table), String.class)));
		return checksums;
	}

	/**
	 * @return names of the changed tables, and of the tables to which these have foreign keys, as records of those show the changed links
	 */
	public Set<String> findAffected(Map<String, String> previousChecksums, Map<String, String> checksums) {
		Set<String> changed = new HashSet<>(checksums.keySet());
		changed.removeIf(table -> checksums.get(table).equals(previousChecksums.get(table)));
		Set<String> affected = new HashSet<>(changed);
		jdbcTemplate.queryForList(REFERENCES).stream()
				.filter(reference -> changed.contains(String.valueOf(reference.get("source"))))
				.forEach(reference -> affected.add(String.valueOf(reference.get("target"))));
		return affected;
	}

}
