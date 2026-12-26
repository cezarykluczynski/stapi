package com.cezarykluczynski.stapi.etl.common.service.step.check.log;

import org.apache.commons.lang3.StringUtils;

import java.util.regex.Pattern;

/**
 * Turns log messages that differ only in names and numbers into the same text.
 */
public final class LogPattern {

	private static final int MAX_LENGTH = 300;
	private static final Pattern VARIABLE_PARTS = Pattern.compile("\"[^\"]*\"|(?<!\\w)'[^']*'(?!\\w)|\\[[^\\]]*]|<[^>]*>|\\d+");

	private LogPattern() {
	}

	public static String of(String message) {
		return StringUtils.abbreviate(VARIABLE_PARTS.matcher(StringUtils.normalizeSpace(message)).replaceAll("#"), MAX_LENGTH);
	}

}
