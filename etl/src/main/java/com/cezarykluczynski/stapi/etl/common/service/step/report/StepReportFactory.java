package com.cezarykluczynski.stapi.etl.common.service.step.report;

import com.cezarykluczynski.stapi.etl.common.service.step.diff.StepDiff;
import com.cezarykluczynski.stapi.etl.common.service.step.diff.StepDiffProperties;
import com.cezarykluczynski.stapi.etl.common.service.step.diff.StepDiffProvider;
import com.cezarykluczynski.stapi.etl.configuration.job.properties.StepToStepPropertiesProvider;
import com.cezarykluczynski.stapi.etl.configuration.job.success.PreviousStepSuccessValidator;
import com.cezarykluczynski.stapi.etl.configuration.job.success.StepValidation;
import com.cezarykluczynski.stapi.etl.mediawiki.statistics.PageFetchEvent;
import com.cezarykluczynski.stapi.etl.mediawiki.statistics.PageFetchStatistics;
import com.google.common.collect.Maps;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.exception.ExceptionUtils;
import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.step.StepExecution;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class StepReportFactory {

	private final StepToStepPropertiesProvider stepToStepPropertiesProvider;
	private final PreviousStepSuccessValidator previousStepSuccessValidator;
	private final StepDiffProvider stepDiffProvider;
	private final StepDiffProperties stepDiffProperties;
	private final PageFetchStatistics pageFetchStatistics;

	public StepReport create(StepExecution stepExecution) {
		String stepName = stepExecution.getStepName();
		boolean completed = BatchStatus.COMPLETED.equals(stepExecution.getStatus());
		StepValidation validation = completed ? previousStepSuccessValidator.validate(stepExecution)
				: StepValidation.notValidated(StepValidation.Outcome.NOT_RUN);
		return new StepReport(StepReport.FORMAT_VERSION, stepName, stepToStepPropertiesProvider.provide().get(stepName).getOrder(),
				stepExecution.getStatus().name(), toInstant(stepExecution.getStartTime()), toInstant(stepExecution.getLastUpdated()),
				stepExecution.getReadCount(), stepExecution.getWriteCount(), failures(stepExecution), diff(stepExecution, validation), validation,
				!completed || previousStepSuccessValidator.stopsEtl(validation), pageFetches(), pageFetchStatistics.getWikiMillis());
	}

	private StepReport.Diff diff(StepExecution stepExecution, StepValidation validation) {
		if (validation.limits() == null) {
			// not validated, so there is no diff either
			return null;
		}
		// cached by the provider during validation
		StepDiff stepDiff = stepDiffProvider.provide(stepExecution);
		return new StepReport.Diff(stepDiffProperties.getPreviousVersionUrl(), stepDiff.getPreviousNamesSize(), stepDiff.getCurrentNamesSize(),
				stepDiff.getUniquePreviousNames(), stepDiff.getUniqueCurrentNames());
	}

	private Map<String, Long> pageFetches() {
		Map<String, Long> pageFetches = Maps.newLinkedHashMap();
		for (PageFetchEvent pageFetchEvent : PageFetchEvent.values()) {
			pageFetches.put(pageFetchEvent.name(), pageFetchStatistics.get(pageFetchEvent));
		}
		return pageFetches;
	}

	private static List<String> failures(StepExecution stepExecution) {
		return stepExecution.getFailureExceptions().stream()
				.flatMap(throwable -> ExceptionUtils.getThrowableList(throwable).stream())
				.map(Throwable::toString)
				.distinct()
				.toList();
	}

	private static Instant toInstant(LocalDateTime localDateTime) {
		return localDateTime == null ? null : localDateTime.atZone(ZoneId.systemDefault()).toInstant();
	}

}
