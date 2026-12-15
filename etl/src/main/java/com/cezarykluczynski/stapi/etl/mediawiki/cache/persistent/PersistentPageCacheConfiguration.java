package com.cezarykluczynski.stapi.etl.mediawiki.cache.persistent;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties({PersistentPageCacheProperties.class})
public class PersistentPageCacheConfiguration {
}
