package com.cezarykluczynski.stapi.etl.common.service.step.check;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties({StepCheckProperties.class})
public class StepCheckConfiguration {
}
