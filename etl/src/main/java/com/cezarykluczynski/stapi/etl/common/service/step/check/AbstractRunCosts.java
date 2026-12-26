package com.cezarykluczynski.stapi.etl.common.service.step.check;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import tools.jackson.databind.ObjectMapper;

/**
 * Adds up what Claude cost in the run, also in earlier processes.
 */
@Slf4j
@RequiredArgsConstructor
public abstract class AbstractRunCosts {

	private final String fileName;
	private final StepCheckStore stepCheckStore;
	private final ObjectMapper objectMapper;

	private Costs costs;

	/**
	 * @return USD
	 */
	public synchronized double getTotal() {
		if (costs == null) {
			costs = stepCheckStore.find(fileName).map(content -> objectMapper.readValue(content, Costs.class)).orElseGet(() -> new Costs(0));
		}
		return costs.total();
	}

	public synchronized void add(double cost) {
		costs = new Costs(getTotal() + cost);
		try {
			stepCheckStore.save(fileName, objectMapper.writeValueAsBytes(costs));
		} catch (RuntimeException e) {
			// the next save writes the total again
			log.error("Failed to save costs to {}.", fileName, e);
		}
	}

	private record Costs(double total) {
	}

}
