package com.cezarykluczynski.stapi.etl.common.service.step.fix;

import com.cezarykluczynski.stapi.etl.common.service.step.check.StepCheckResult;
import com.cezarykluczynski.stapi.etl.common.service.step.check.StepCheckStore;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.util.stream.IntStream;

/**
 * Keeps corrections in the folder of the run: fixes/STEP/NUMBER/fix.json and fix.patch, and which one is the last in fixes/latest.json.
 */
@Service
@RequiredArgsConstructor
public class StepFixStore {

	private static final String JSON = "json";
	private static final String LATEST = "fixes/latest.json";

	private final StepCheckStore stepCheckStore;
	private final StepFixCosts stepFixCosts;
	private final ObjectMapper objectMapper;

	/**
	 * @return how many times a correction of the step was tried
	 */
	public int count(StepCheckResult stepCheckResult) {
		return findLastNumber(stepCheckResult.stepOrder(), stepCheckResult.stepName());
	}

	/**
	 * @param patch null when there is none; one that was not proven gets another name, for the maintainer only
	 */
	public void save(StepFixResult stepFixResult, String patch) {
		int number = findLastNumber(stepFixResult.stepOrder(), stepFixResult.stepName()) + 1;
		if (patch != null) {
			stepCheckStore.save(createName(stepFixResult.stepOrder(), stepFixResult.stepName(), number,
					stepFixResult.successful() ? "patch" : "rejected.patch"),
					patch.getBytes(StandardCharsets.UTF_8));
		}
		stepCheckStore.save(createName(stepFixResult.stepOrder(), stepFixResult.stepName(), number, JSON),
				objectMapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(stepFixResult));
		stepCheckStore.save(LATEST, objectMapper.writeValueAsBytes(new LatestFix(createFolder(stepFixResult.stepOrder(), stepFixResult.stepName(),
				number), stepFixResult.successful(), stepFixResult.title(), stepFixResult.reason())));
	}

	public double getTotalCost() {
		return stepFixCosts.getTotal();
	}

	public void addCost(double cost) {
		stepFixCosts.add(cost);
	}

	private int findLastNumber(int stepOrder, String stepName) {
		return (int) IntStream.iterate(1, number -> number + 1)
				.takeWhile(number -> stepCheckStore.find(createName(stepOrder, stepName, number, JSON)).isPresent())
				.count();
	}

	private static String createName(int stepOrder, String stepName, int number, String extension) {
		return String.format("fixes/%s/fix.%s", createFolder(stepOrder, stepName, number), extension);
	}

	private static String createFolder(int stepOrder, String stepName, int number) {
		return String.format("step_%02d_%s/%d", stepOrder, stepName, number);
	}

}
