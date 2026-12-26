package com.cezarykluczynski.stapi.etl.common.service.step.check;

import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

/**
 * Costs of all checks of the run, also those of steps that ran more than once.
 */
@Service
public class StepCheckCosts extends AbstractRunCosts {

	public StepCheckCosts(StepCheckStore stepCheckStore, ObjectMapper objectMapper) {
		super("check-costs.json", stepCheckStore, objectMapper);
	}

}
