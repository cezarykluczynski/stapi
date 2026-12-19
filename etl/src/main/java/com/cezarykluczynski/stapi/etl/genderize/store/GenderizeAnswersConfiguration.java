package com.cezarykluczynski.stapi.etl.genderize.store;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties({GenderizeAnswersS3Properties.class})
public class GenderizeAnswersConfiguration {
}
