package com.cezarykluczynski.stapi.etl.common.service.step.check.difference;

import com.cezarykluczynski.stapi.etl.common.service.step.check.AcceptedChecks;
import com.cezarykluczynski.stapi.etl.common.service.step.check.StepCheckResult;
import com.cezarykluczynski.stapi.etl.common.service.step.check.StepCheckStore;
import com.cezarykluczynski.stapi.etl.common.service.step.check.compare.Difference;
import com.cezarykluczynski.stapi.etl.configuration.job.properties.StepToStepPropertiesProvider;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

import java.util.Collection;
import java.util.HashSet;
import java.util.Set;

/**
 * Differences that were reported by the checks of earlier steps in this run, also when these ran in another process.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReportedDifferences {

	private final StepCheckStore stepCheckStore;
	private final AcceptedChecks acceptedChecks;
	private final StepToStepPropertiesProvider stepToStepPropertiesProvider;
	private final ObjectMapper objectMapper;

	private Set<Difference> differences;

	public synchronized boolean contains(Difference difference, int stepOrder) {
		if (differences == null) {
			differences = load(stepOrder);
		}
		return differences.contains(difference);
	}

	public synchronized void add(Collection<Difference> reportedDifferences) {
		if (differences != null) {
			differences.addAll(reportedDifferences);
		}
	}

	private Set<Difference> load(int stepOrder) {
		Set<Difference> loadedDifferences = new HashSet<>();
		stepToStepPropertiesProvider.provide().forEach((stepName, stepProperties) -> {
			if (stepProperties.getOrder() <= stepOrder) {
				acceptedChecks.find(stepProperties.getOrder(), stepName)
						.ifPresent(acceptedCheck -> loadedDifferences.addAll(acceptedCheck.differences()));
			}
			if (stepProperties.getOrder() < stepOrder) {
				stepCheckStore.find(StepCheckResult.createFileName(stepProperties.getOrder(), stepName))
						.map(content -> objectMapper.readValue(content, StepCheckResult.class))
						// the others were not explained, or the step is repeated after a fix
						.filter(stepCheckResult -> stepCheckResult.failure() == null && !stepCheckResult.stopsEtl())
						.ifPresent(stepCheckResult -> loadedDifferences.addAll(stepCheckResult.differences()));
			}
		});
		log.info("Checks of earlier steps have reported {} differences.", loadedDifferences.size());
		return loadedDifferences;
	}

}
