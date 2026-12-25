package com.cezarykluczynski.stapi.etl.common.service.step.check.tool;

import java.util.List;

/**
 * Lines found by a search, of which only the first ones are shown.
 */
final class FoundLines {

	private static final int MAX_LINES = 100;

	private FoundLines() {
	}

	static String toText(List<String> lines) {
		String shown = lines.size() > MAX_LINES ? String.format(", the first %d", MAX_LINES) : "";
		return String.format("%d lines found%s:%n%s", lines.size(), shown, String.join("\n", lines.subList(0, Math.min(MAX_LINES, lines.size()))));
	}

}
