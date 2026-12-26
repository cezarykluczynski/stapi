package com.cezarykluczynski.stapi.etl.common.service.step.fix.proof;

import com.cezarykluczynski.stapi.etl.common.service.step.check.compare.Difference;
import org.apache.commons.lang3.StringUtils;

public final class DifferenceFormatter {

	private static final int MAX_VALUE_LENGTH = 200;

	private DifferenceFormatter() {
	}

	public static String format(Difference difference) {
		if (difference.field() == null) {
			return String.format("%s %s: %s", difference.entityType(), difference.kind(), difference.name());
		}
		return String.format("%s %s: %s, %s: %s -> %s", difference.entityType(), difference.kind(), difference.name(), difference.field(),
				abbreviate(difference.oldValue()), abbreviate(difference.newValue()));
	}

	private static String abbreviate(String value) {
		return value == null ? "empty" : StringUtils.abbreviate(value, MAX_VALUE_LENGTH);
	}

}
