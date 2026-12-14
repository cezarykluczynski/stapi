package com.cezarykluczynski.stapi.etl.configuration.job.headless;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties({HeadlessEtlProperties.class})
public class HeadlessEtlConfiguration {
}
