package com.cezarykluczynski.stapi.etl.common.service.step.report;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties({StepReportProperties.class})
public class StepReportConfiguration {
}
