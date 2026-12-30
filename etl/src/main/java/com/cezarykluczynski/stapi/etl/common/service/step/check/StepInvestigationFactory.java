package com.cezarykluczynski.stapi.etl.common.service.step.check;

import com.cezarykluczynski.stapi.etl.common.service.step.check.compare.DifferenceGrouper;
import com.cezarykluczynski.stapi.etl.common.service.step.check.difference.StepDifferences;
import com.cezarykluczynski.stapi.etl.common.service.step.check.investigation.StepInvestigation;
import com.cezarykluczynski.stapi.etl.common.service.step.check.log.NewLogMessagesFinder;
import com.cezarykluczynski.stapi.etl.common.service.step.check.log.StepLogCollector;
import com.cezarykluczynski.stapi.etl.common.service.step.check.tool.GitRepository;
import com.cezarykluczynski.stapi.etl.configuration.job.properties.StepToStepPropertiesProvider;
import com.cezarykluczynski.stapi.etl.configuration.job.success.PreviousStepSuccessValidator;
import com.cezarykluczynski.stapi.etl.configuration.job.success.StepValidation;
import lombok.RequiredArgsConstructor;
import org.springframework.batch.core.step.StepExecution;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneOffset;

/**
 * Puts together what Claude is told about a finished step.
 */
@Service
@RequiredArgsConstructor
public class StepInvestigationFactory {

	private final StepToStepPropertiesProvider stepToStepPropertiesProvider;
	private final DifferenceGrouper differenceGrouper;
	private final NewLogMessagesFinder newLogMessagesFinder;
	private final StepLogCollector stepLogCollector;
	private final PreviousStepSuccessValidator previousStepSuccessValidator;
	private final GitRepository gitRepository;
	private final StepCheckStore stepCheckStore;
	private final ObjectMapper objectMapper;

	public StepInvestigation create(StepExecution stepExecution, String firstStepOfProcess, String releaseVersion, StepDifferences stepDifferences) {
		String stepName = stepExecution.getStepName();
		int stepOrder = stepToStepPropertiesProvider.provide().get(stepName).getOrder();
		return new StepInvestigation(stepName, stepOrder, stepToStepPropertiesProvider.provide().size(), firstStepOfProcess,
				gitRepository.readCommit(), releaseVersion, findReleaseDate(stepOrder, stepName, releaseVersion), stepExecution.getReadCount(),
				stepExecution.getWriteCount(), stepDifferences.releaseCount(), describe(previousStepSuccessValidator.validate(stepExecution)),
				differenceGrouper.group(stepDifferences.differences()), stepDifferences.setAsideCount(),
				newLogMessagesFinder.find(stepOrder, stepName, releaseVersion, stepLogCollector.getPatterns()), stepLogCollector.getLines());
	}

	/**
	 * Day on which the same step ran for the release, or the first day of the month of its data version.
	 */
	private LocalDate findReleaseDate(int stepOrder, String stepName, String releaseVersion) {
		return stepCheckStore.findInPreviousRun(releaseVersion, String.format("step_%02d_%s.json", stepOrder, stepName))
				.map(content -> objectMapper.readTree(content).path("startedAt").asString())
				.map(startedAt -> Instant.parse(startedAt).atZone(ZoneOffset.UTC).toLocalDate())
				.orElseGet(() -> YearMonth.parse(releaseVersion).atDay(1));
	}

	private static String describe(StepValidation stepValidation) {
		if (stepValidation.outcome() != StepValidation.Outcome.FAILED) {
			return stepValidation.outcome().name();
		}
		return String.format("%s, removed names within limit: %s, added names within limit: %s", stepValidation.outcome(),
				stepValidation.removedWithinLimit(), stepValidation.addedWithinLimit());
	}

}
