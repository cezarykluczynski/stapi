package com.cezarykluczynski.stapi.etl.mediawiki.cache.persistent;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties({PersistentPageCacheProperties.class, PersistentPageCacheS3Properties.class})
public class PersistentPageCacheConfiguration {
}
