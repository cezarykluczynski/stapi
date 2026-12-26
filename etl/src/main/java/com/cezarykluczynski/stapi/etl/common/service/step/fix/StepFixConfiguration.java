package com.cezarykluczynski.stapi.etl.common.service.step.fix;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties({StepFixProperties.class})
public class StepFixConfiguration {
}
