package com.cezarykluczynski.stapi.etl.common.service.step.check.log;

import com.cezarykluczynski.stapi.etl.common.service.step.check.AcceptedChecks;
import com.cezarykluczynski.stapi.etl.common.service.step.check.StepCheckResult;
import com.cezarykluczynski.stapi.etl.common.service.step.check.StepCheckStore;
import com.cezarykluczynski.stapi.etl.common.service.step.check.investigation.StepInvestigation;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Finds warnings and errors that the same step of the previous run did not have, or had much less often, and that were not accepted.
 */
@Service
@RequiredArgsConstructor
public class NewLogMessagesFinder {

	private static final int MAX_MESSAGES = 30;
	private static final int MULTIPLE = 3;
	private static final int MIN_INCREASE = 10;
	private static final String WARN = "WARN";

	private final StepCheckStore stepCheckStore;
	private final AcceptedChecks acceptedChecks;
	private final ObjectMapper objectMapper;

	public List<StepInvestigation.LogMessage> find(int stepOrder, String stepName, String releaseVersion,
			Map<String, Integer> patterns) {
		Map<String, Integer> previousPatterns = new HashMap<>();
		stepCheckStore.findInPreviousRun(releaseVersion, StepCheckResult.createFileName(stepOrder, stepName))
				.map(content -> objectMapper.readValue(content, StepCheckResult.class))
				.ifPresent(previousCheck -> previousPatterns.putAll(previousCheck.logPatterns()));
		acceptedChecks.find(stepOrder, stepName).ifPresent(acceptedCheck -> acceptedCheck.logPatterns()
				.forEach((logPattern, count) -> previousPatterns.merge(logPattern, count, Math::max)));
		List<Map.Entry<String, Integer>> newPatterns = patterns.entrySet().stream()
				.filter(pattern -> isNew(pattern.getValue(), previousPatterns.getOrDefault(pattern.getKey(), 0)))
				// errors first, then the most frequent ones
				.sorted(Comparator.comparing((Map.Entry<String, Integer> pattern) -> pattern.getKey().startsWith(WARN))
						.thenComparing(Map.Entry.<String, Integer>comparingByValue().reversed())
						.thenComparing(Map.Entry.comparingByKey()))
				.toList();
		List<StepInvestigation.LogMessage> logMessages = new ArrayList<>();
		newPatterns.stream().limit(MAX_MESSAGES).forEach(pattern -> logMessages.add(createLogMessage(logMessages.size() + 1, pattern.getKey(),
				pattern.getValue(), previousPatterns.getOrDefault(pattern.getKey(), 0))));
		if (newPatterns.size() > MAX_MESSAGES) {
			int count = newPatterns.stream().skip(MAX_MESSAGES).mapToInt(Map.Entry::getValue).sum();
			logMessages.add(createLogMessage(logMessages.size() + 1, String.format("%s %d other kinds of messages, which are in the log", WARN,
					newPatterns.size() - MAX_MESSAGES), count, 0));
		}
		return logMessages;
	}

	private static boolean isNew(int count, int previousCount) {
		return previousCount == 0 || count >= previousCount * MULTIPLE && count - previousCount >= MIN_INCREASE;
	}

	private static StepInvestigation.LogMessage createLogMessage(int number, String pattern, int count, int previousCount) {
		int levelEnd = pattern.indexOf(' ');
		return new StepInvestigation.LogMessage("L" + number, pattern.substring(0, levelEnd), count, previousCount, pattern.substring(levelEnd + 1));
	}

}
