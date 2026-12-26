package com.cezarykluczynski.stapi.etl.common.service.step.fix.repeat;

import com.cezarykluczynski.stapi.etl.common.service.step.check.log.LogPattern;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Counts warnings and errors in the output of the application, by the same patterns as StepLogCollector does in a running one.
 */
@Service
class RepeatLogReader {

	private static final Pattern LINE = Pattern.compile("^\\S+ \\S+\\s+(WARN|ERROR)\\s+\\d+\\s+(\\S+)\\s+:: (.*)$");
	private static final Pattern THROWABLE = Pattern.compile("^([a-zA-Z_$][\\w$]*(?:\\.[\\w$]+)+): (.*)$");

	Map<String, Integer> countPatterns(List<String> log) {
		Map<String, Integer> patterns = new TreeMap<>();
		for (int number = 0; number < log.size(); number++) {
			Matcher line = LINE.matcher(log.get(number));
			if (line.matches()) {
				String loggerName = line.group(2);
				String message = String.format("%s %s: %s%s", line.group(1), loggerName.substring(loggerName.lastIndexOf('.') + 1),
						line.group(3).stripTrailing(), number + 1 < log.size() ? describeThrowable(log.get(number + 1)) : "");
				patterns.merge(LogPattern.of(message), 1, Integer::sum);
			}
		}
		return patterns;
	}

	private static String describeThrowable(String nextLine) {
		Matcher throwable = THROWABLE.matcher(nextLine);
		return throwable.matches() ? String.format(" (%s: %s)", throwable.group(1), throwable.group(2)) : "";
	}

}
