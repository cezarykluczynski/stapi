package com.cezarykluczynski.stapi.etl.common.service.step.check.tool;

import com.cezarykluczynski.stapi.etl.common.service.step.check.StepCheckProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.support.rowset.SqlRowSet;
import org.springframework.jdbc.support.rowset.SqlRowSetMetaData;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

/**
 * Reads the database of the current run with its own user, who has no other rights. It makes its own connections instead of being a bean of
 * type DataSource, which would replace the one of the application.
 */
@Service
@RequiredArgsConstructor
public class ReadOnlyDatabase {

	private static final int MAX_ROWS = 200;
	private static final int TIMEOUT_SECONDS = 30;
	private static final String SEPARATOR = " | ";

	private final StepCheckProperties stepCheckProperties;

	public String query(String sql) {
		return toText(createJdbcTemplate().queryForRowSet(sql));
	}

	JdbcTemplate createJdbcTemplate() {
		StepCheckProperties.Database database = stepCheckProperties.getDatabase();
		Properties properties = new Properties();
		// refuses changes even when the user could make them
		properties.setProperty("readOnly", "true");
		properties.setProperty("readOnlyMode", "always");
		properties.setProperty("user", database.getUsername());
		properties.setProperty("password", database.getPassword());
		JdbcTemplate jdbcTemplate = new JdbcTemplate(new DriverManagerDataSource(database.getUrl(), properties));
		jdbcTemplate.setQueryTimeout(TIMEOUT_SECONDS);
		// one more, to know whether there are more
		jdbcTemplate.setMaxRows(MAX_ROWS + 1);
		return jdbcTemplate;
	}

	static String toText(SqlRowSet rowSet) {
		SqlRowSetMetaData metaData = rowSet.getMetaData();
		List<String> lines = new ArrayList<>();
		List<String> columns = new ArrayList<>();
		for (int column = 1; column <= metaData.getColumnCount(); column++) {
			columns.add(metaData.getColumnLabel(column));
		}
		lines.add(String.join(SEPARATOR, columns));
		while (rowSet.next()) {
			if (lines.size() > MAX_ROWS) {
				lines.add("[more than " + MAX_ROWS + " rows]");
				break;
			}
			List<String> values = new ArrayList<>();
			for (int column = 1; column <= metaData.getColumnCount(); column++) {
				values.add(String.valueOf(rowSet.getString(column)));
			}
			lines.add(String.join(SEPARATOR, values));
		}
		return String.join("\n", lines);
	}

}
