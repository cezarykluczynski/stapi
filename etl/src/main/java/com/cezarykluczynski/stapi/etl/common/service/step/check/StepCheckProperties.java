package com.cezarykluczynski.stapi.etl.common.service.step.check;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Data
@ConfigurationProperties(prefix = "etl.step-check")
public class StepCheckProperties {

	/**
	 * How many records are read from one API at once. More than 10 made stapi.co slower.
	 */
	private int parallelRequests = 10;

}
