package com.cezarykluczynski.stapi.etl.common.service.step.fix;

import com.cezarykluczynski.stapi.etl.common.service.step.check.StepCheckResult;
import com.cezarykluczynski.stapi.etl.common.service.step.check.StepCheckStore;
import com.cezarykluczynski.stapi.etl.common.service.step.check.compare.DifferenceGrouper;
import com.cezarykluczynski.stapi.etl.common.service.step.check.investigation.StepInvestigation;
import com.cezarykluczynski.stapi.etl.common.service.step.check.log.NewLogMessagesFinder;
import com.cezarykluczynski.stapi.etl.common.service.step.check.snapshot.ReleaseSnapshotProvider;
import com.cezarykluczynski.stapi.etl.configuration.job.properties.StepProperties;
import com.cezarykluczynski.stapi.etl.configuration.job.properties.StepToStepPropertiesProvider;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class FixTaskFactory {

	private final StepToStepPropertiesProvider stepToStepPropertiesProvider;
	private final StepCheckStore stepCheckStore;
	private final DifferenceGrouper differenceGrouper;
	private final NewLogMessagesFinder newLogMessagesFinder;
	private final ReleaseSnapshotProvider releaseSnapshotProvider;
	private final ObjectMapper objectMapper;

	/**
	 * Finds the check or the failed step that stopped the run: the last one, as no step runs after it.
	 */
	public FixTask create() {
		StepCheckResult stepCheckResult = stepToStepPropertiesProvider.provide().entrySet().stream()
				.sorted(Comparator.comparing((Map.Entry<String, StepProperties> step) -> step.getValue().getOrder()).reversed())
				.map(step -> stepCheckStore.find(StepCheckResult.createFileName(step.getValue().getOrder(), step.getKey())))
				.flatMap(Optional::stream)
				.findFirst()
				.map(content -> objectMapper.readValue(content, StepCheckResult.class))
				.filter(StepCheckResult::stopsEtl)
				.orElseThrow(() -> new IllegalStateException("This run was not stopped by a check or a failed step."));
		return new FixTask(stepCheckResult, createStepInvestigation(stepCheckResult));
	}

	/**
	 * Only with what the tools need.
	 */
	private StepInvestigation createStepInvestigation(StepCheckResult stepCheckResult) {
		String stepName = stepCheckResult.stepName();
		return new StepInvestigation(stepName, stepCheckResult.stepOrder(), stepToStepPropertiesProvider.provide().size(), stepName, null, null,
				LocalDate.EPOCH, 0, 0, null, null, differenceGrouper.group(stepCheckResult.differences()), stepCheckResult.setAsideCount(),
				newLogMessagesFinder.find(stepCheckResult.stepOrder(), stepName, releaseSnapshotProvider.provideVersion(),
						stepCheckResult.logPatterns()), List.of());
	}

}
