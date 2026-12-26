package com.cezarykluczynski.stapi.etl.common.service.step.fix;

import com.cezarykluczynski.stapi.etl.common.service.step.check.AbstractRunCosts;
import com.cezarykluczynski.stapi.etl.common.service.step.check.StepCheckStore;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

/**
 * Costs of all corrections of the run.
 */
@Service
public class StepFixCosts extends AbstractRunCosts {

	public StepFixCosts(StepCheckStore stepCheckStore, ObjectMapper objectMapper) {
		super("fixes/costs.json", stepCheckStore, objectMapper);
	}

}
