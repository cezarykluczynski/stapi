package com.cezarykluczynski.stapi.etl.common.service.step.check;

import com.cezarykluczynski.stapi.etl.common.service.step.check.log.StepLogCollector;
import com.cezarykluczynski.stapi.etl.configuration.job.properties.StepToStepPropertiesProvider;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.exception.ExceptionUtils;
import org.springframework.batch.core.step.StepExecution;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Saves why a step failed, where its check would save the result: for the correction of the code, and for the email to the maintainer.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FailedStepRecorder {

	private static final int MAX_LINES = 80;
	private static final int MAX_LINES_FOR_PEOPLE = 12;
	private static final String NEW_LINE = "\n";

	private final StepCheckProperties stepCheckProperties;
	private final StepToStepPropertiesProvider stepToStepPropertiesProvider;
	private final StepLogCollector stepLogCollector;
	private final StepCheckStore stepCheckStore;
	private final ObjectMapper objectMapper;

	/**
	 * Does nothing without checks, which have the place to save it. Never throws, because the run stops anyway.
	 */
	public void record(StepExecution stepExecution) {
		record(stepExecution.getStepName(), describe(stepExecution));
	}

	/**
	 * For a step that failed before it had an execution.
	 */
	public void record(String stepName, Throwable throwable) {
		record(stepName, describe(throwable));
	}

	private void record(String stepName, List<String> error) {
		if (!stepCheckProperties.isEnabled()) {
			return;
		}
		try {
			int stepOrder = stepToStepPropertiesProvider.provide().get(stepName).getOrder();
			StepCheckResult stepCheckResult = StepCheckResult.ofFailedStep(stepName, stepOrder, join(error, MAX_LINES),
					stepLogCollector.getPatterns());
			stepCheckStore.save(StepCheckResult.createFileName(stepOrder, stepName),
					objectMapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(stepCheckResult));
			stepCheckStore.save(StepCheckStore.PROBLEM_FILE_NAME, String.format("Step %d, %s, failed:%n%n%s", stepOrder, stepName,
					join(error, MAX_LINES_FOR_PEOPLE)).getBytes(StandardCharsets.UTF_8));
		} catch (RuntimeException e) {
			log.error("Failed to save why step {} failed.", stepName, e);
		}
	}

	/**
	 * The cause comes first, as it matters most.
	 */
	private static List<String> describe(StepExecution stepExecution) {
		List<String> lines = stepExecution.getFailureExceptions().stream()
				.flatMap(throwable -> describe(throwable).stream())
				.toList();
		return lines.isEmpty() ? List.of(String.format("Status %s without an exception. %s", stepExecution.getStatus(),
				stepExecution.getExitStatus().getExitDescription()).trim()) : lines;
	}

	private static List<String> describe(Throwable throwable) {
		return Arrays.asList(ExceptionUtils.getRootCauseStackTrace(throwable));
	}

	private static String join(List<String> lines, int maxLines) {
		return lines.stream().limit(maxLines).collect(Collectors.joining(NEW_LINE));
	}

}
