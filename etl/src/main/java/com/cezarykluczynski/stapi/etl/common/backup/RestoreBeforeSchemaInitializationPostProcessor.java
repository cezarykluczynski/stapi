package com.cezarykluczynski.stapi.etl.common.backup;

import org.apache.commons.lang3.ArrayUtils;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Makes the beans that create or migrate the schema wait for {@link PostgresCheckpointRestorer}.
 */
@Component
@ConditionalOnProperty(value = "etl.checkpoint.restore.enabled", havingValue = "true")
public class RestoreBeforeSchemaInitializationPostProcessor implements BeanFactoryPostProcessor {

	static final List<String> SCHEMA_INITIALIZING_BEAN_NAMES = List.of("liquibase", "batchDataSourceInitializer");

	@Override
	public void postProcessBeanFactory(ConfigurableListableBeanFactory beanFactory) {
		for (String beanName : SCHEMA_INITIALIZING_BEAN_NAMES) {
			if (beanFactory.containsBeanDefinition(beanName)) {
				BeanDefinition beanDefinition = beanFactory.getBeanDefinition(beanName);
				beanDefinition.setDependsOn(ArrayUtils.add(beanDefinition.getDependsOn(), PostgresCheckpointRestorer.BEAN_NAME));
			}
		}
	}

}
