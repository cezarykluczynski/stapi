package com.cezarykluczynski.stapi.etl.common.service.step.check;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

/**
 * Adds up what all checks of the run cost, also those in earlier processes and those of steps that ran more than once.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class StepCheckCosts {

	private static final String FILE_NAME = "check-costs.json";

	private final StepCheckStore stepCheckStore;
	private final ObjectMapper objectMapper;

	private Costs costs;

	/**
	 * @return USD
	 */
	public synchronized double getTotal() {
		if (costs == null) {
			costs = stepCheckStore.find(FILE_NAME).map(content -> objectMapper.readValue(content, Costs.class)).orElseGet(() -> new Costs(0));
		}
		return costs.total();
	}

	public synchronized void add(double cost) {
		costs = new Costs(getTotal() + cost);
		try {
			stepCheckStore.save(FILE_NAME, objectMapper.writeValueAsBytes(costs));
		} catch (RuntimeException e) {
			// the next save writes the total again
			log.error("Failed to save the costs of the checks.", e);
		}
	}

	private record Costs(double total) {
	}

}
