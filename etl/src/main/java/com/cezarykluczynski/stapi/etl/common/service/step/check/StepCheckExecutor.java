package com.cezarykluczynski.stapi.etl.common.service.step.check;

import com.cezarykluczynski.stapi.etl.common.service.step.check.difference.StepDifferences;
import com.cezarykluczynski.stapi.etl.common.service.step.check.difference.StepDifferencesFinder;
import com.cezarykluczynski.stapi.etl.common.service.step.check.investigation.InvestigationResult;
import com.cezarykluczynski.stapi.etl.common.service.step.check.investigation.StepInvestigation;
import com.cezarykluczynski.stapi.etl.common.service.step.check.investigation.StepInvestigator;
import com.cezarykluczynski.stapi.etl.common.service.step.check.log.StepLogCollector;
import com.cezarykluczynski.stapi.etl.common.service.step.check.snapshot.ReleaseSnapshotProvider;
import com.cezarykluczynski.stapi.etl.configuration.job.properties.StepToStepPropertiesProvider;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.batch.core.step.StepExecution;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;

/**
 * Checks the data after a step: compares it with the release, and lets Claude investigate the differences. A check that fails itself never stops
 * the ETL; what it did not report is found again by the check of the next step.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class StepCheckExecutor {

	/**
	 * Read by the state machine in terraform/state-machine.tf.
	 */
	private static final String PROBLEM_FILE_NAME = "problem.txt";

	private final StepCheckProperties stepCheckProperties;
	private final ReleaseSnapshotProvider releaseSnapshotProvider;
	private final StepDifferencesFinder stepDifferencesFinder;
	private final StepInvestigationFactory stepInvestigationFactory;
	private final StepInvestigator stepInvestigator;
	private final StepLogCollector stepLogCollector;
	private final StepToStepPropertiesProvider stepToStepPropertiesProvider;
	private final StepCheckReportFormatter stepCheckReportFormatter;
	private final StepCheckStore stepCheckStore;
	private final StepCheckCosts stepCheckCosts;
	private final ObjectMapper objectMapper;

	private String firstStepOfProcess;

	/**
	 * @return false when the ETL has to stop, because the data has a problem that a change in the code would correct, or a serious one
	 */
	public boolean execute(StepExecution stepExecution) {
		if (!stepCheckProperties.isEnabled()) {
			return true;
		}
		String stepName = stepExecution.getStepName();
		if (firstStepOfProcess == null) {
			firstStepOfProcess = stepName;
		}
		StepCheckResult stepCheckResult;
		try {
			stepCheckResult = check(stepExecution);
		} catch (RuntimeException e) {
			log.error("Step {} could not be checked.", stepName, e);
			stepCheckResult = createResult(stepName, null, InvestigationResult.ofFailure(e.toString(), 0, 0));
		}
		save(stepCheckResult);
		logResult(stepCheckResult);
		return !stepCheckResult.stopsEtl();
	}

	private StepCheckResult check(StepExecution stepExecution) {
		String stepName = stepExecution.getStepName();
		String releaseVersion = releaseSnapshotProvider.provideVersion();
		StepDifferences stepDifferences = stepDifferencesFinder.find(stepName, releaseVersion);
		StepInvestigation stepInvestigation = stepInvestigationFactory.create(stepExecution, firstStepOfProcess, releaseVersion, stepDifferences);
		InvestigationResult investigationResult;
		if (stepInvestigation.differenceGroups().isEmpty() && stepInvestigation.logMessages().isEmpty()) {
			investigationResult = new InvestigationResult(null, null, 0, 0);
		} else if (stepCheckCosts.getTotal() >= stepCheckProperties.getClaude().getMaxTotalCost()) {
			investigationResult = InvestigationResult.ofFailure("The cost limit of all checks is reached", 0, 0);
		} else {
			investigationResult = stepInvestigator.investigate(stepInvestigation);
			stepCheckCosts.add(investigationResult.cost());
		}
		StepCheckResult stepCheckResult = createResult(stepName, stepDifferences, investigationResult);
		if (stepCheckResult.failure() == null) {
			stepDifferencesFinder.markReported(stepDifferences);
			stepLogCollector.reset();
		}
		return stepCheckResult;
	}

	private StepCheckResult createResult(String stepName, StepDifferences stepDifferences, InvestigationResult investigationResult) {
		boolean stopsEtl = investigationResult.report() != null && investigationResult.report().stopsEtl();
		return new StepCheckResult(StepCheckResult.FORMAT_VERSION, stepName, stepToStepPropertiesProvider.provide().get(stepName).getOrder(),
				stopsEtl, investigationResult.report(), investigationResult.failure(),
				stepDifferences == null ? null : stepDifferences.differences(), stepDifferences == null ? 0 : stepDifferences.setAsideCount(),
				stepLogCollector.getPatterns(), investigationResult.requests(), investigationResult.cost());
	}

	private void save(StepCheckResult stepCheckResult) {
		try {
			stepCheckStore.save(StepCheckResult.createFileName(stepCheckResult.stepOrder(), stepCheckResult.stepName()),
					objectMapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(stepCheckResult));
			if (stepCheckResult.stopsEtl()) {
				stepCheckStore.save(PROBLEM_FILE_NAME, stepCheckReportFormatter.format(stepCheckResult).getBytes(StandardCharsets.UTF_8));
			}
		} catch (RuntimeException e) {
			log.error("Failed to save the check of step {}.", stepCheckResult.stepName(), e);
		}
	}

	private void logResult(StepCheckResult stepCheckResult) {
		String stepName = stepCheckResult.stepName();
		if (stepCheckResult.failure() != null) {
			log.warn("Step {} was not checked: {}.", stepName, stepCheckResult.failure());
		} else if (stepCheckResult.report() == null) {
			log.info("Check of step {}: no new differences or messages.", stepName);
		} else {
			log.info(String.format("Check of step %s: %s, %d new differences, %.2f USD, %.2f USD in total. %s", stepName,
					stepCheckResult.report().verdict(), stepCheckResult.differences().size(), stepCheckResult.cost(),
					stepCheckCosts.getTotal(), stepCheckResult.report().summary()));
		}
	}

}
