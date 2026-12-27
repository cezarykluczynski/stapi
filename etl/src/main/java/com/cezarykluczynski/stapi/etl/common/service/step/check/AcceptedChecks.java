package com.cezarykluczynski.stapi.etl.common.service.step.check;

import com.cezarykluczynski.stapi.etl.common.service.step.check.compare.Difference;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;

/**
 * Keeps what checks that stopped the run had found, once the maintainer accepts it with etl.step-check.accepted-step. When the step runs again,
 * its check then stops the run only for something else.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AcceptedChecks {

	private final StepCheckProperties stepCheckProperties;
	private final StepCheckStore stepCheckStore;
	private final ObjectMapper objectMapper;

	/**
	 * @return all accepted differences and log messages of the step, if there are any
	 */
	public Optional<StepCheckResult> find(int stepOrder, String stepName) {
		String acceptedFileName = String.format("step_%02d_%s.accepted.json", stepOrder, stepName);
		Optional<StepCheckResult> acceptedCheck = read(acceptedFileName);
		if (!stepName.equals(stepCheckProperties.getAcceptedStep())) {
			return acceptedCheck;
		}
		// still there, as the step has not been checked again yet
		Optional<StepCheckResult> stoppedCheck = read(StepCheckResult.createFileName(stepOrder, stepName))
				.filter(stepCheckResult -> stepCheckResult.stopsEtl() && !stepCheckResult.stepFailed());
		if (stoppedCheck.isEmpty()) {
			if (acceptedCheck.isEmpty()) {
				log.warn("Step {} is set as accepted, but no check of it has stopped this run.", stepName);
			}
			return acceptedCheck;
		}
		StepCheckResult newlyAcceptedCheck = acceptedCheck.map(earlierCheck -> merge(earlierCheck, stoppedCheck.get())).orElseGet(stoppedCheck::get);
		if (!newlyAcceptedCheck.equals(acceptedCheck.orElse(null))) {
			stepCheckStore.save(acceptedFileName, objectMapper.writeValueAsBytes(newlyAcceptedCheck));
			log.info("Accepted {} differences of step {}.", newlyAcceptedCheck.differences().size(), stepName);
		}
		return Optional.of(newlyAcceptedCheck);
	}

	private Optional<StepCheckResult> read(String fileName) {
		return stepCheckStore.find(fileName).map(content -> objectMapper.readValue(content, StepCheckResult.class));
	}

	private static StepCheckResult merge(StepCheckResult earlierCheck, StepCheckResult laterCheck) {
		Set<Difference> differences = new LinkedHashSet<>(earlierCheck.differences());
		differences.addAll(laterCheck.differences());
		Map<String, Integer> logPatterns = new TreeMap<>(earlierCheck.logPatterns());
		laterCheck.logPatterns().forEach((logPattern, count) -> logPatterns.merge(logPattern, count, Math::max));
		return new StepCheckResult(laterCheck.formatVersion(), laterCheck.stepName(), laterCheck.stepOrder(), laterCheck.stopsEtl(),
				laterCheck.report(), laterCheck.failure(), List.copyOf(differences), laterCheck.setAsideCount(), logPatterns, laterCheck.requests(),
				laterCheck.cost());
	}

}
