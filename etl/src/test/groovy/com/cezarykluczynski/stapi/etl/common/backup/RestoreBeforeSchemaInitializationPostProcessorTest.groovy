package com.cezarykluczynski.stapi.etl.common.backup

import org.springframework.beans.factory.support.DefaultListableBeanFactory
import org.springframework.beans.factory.support.RootBeanDefinition
import spock.lang.Specification

class RestoreBeforeSchemaInitializationPostProcessorTest extends Specification {

	RestoreBeforeSchemaInitializationPostProcessor restoreBeforeSchemaInitializationPostProcessor

	void setup() {
		restoreBeforeSchemaInitializationPostProcessor = new RestoreBeforeSchemaInitializationPostProcessor()
	}

	void "makes Liquibase and Spring Batch schema initializer depend on restorer, keeping their other dependencies"() {
		given:
		DefaultListableBeanFactory beanFactory = new DefaultListableBeanFactory()
		RootBeanDefinition liquibaseBeanDefinition = new RootBeanDefinition(Object)
		liquibaseBeanDefinition.dependsOn = ['dataSource'] as String[]
		beanFactory.registerBeanDefinition('liquibase', liquibaseBeanDefinition)
		beanFactory.registerBeanDefinition('batchDataSourceInitializer', new RootBeanDefinition(Object))
		beanFactory.registerBeanDefinition('otherBean', new RootBeanDefinition(Object))

		when:
		restoreBeforeSchemaInitializationPostProcessor.postProcessBeanFactory(beanFactory)

		then:
		beanFactory.getBeanDefinition('liquibase').dependsOn as List == ['dataSource', PostgresCheckpointRestorer.BEAN_NAME]
		beanFactory.getBeanDefinition('batchDataSourceInitializer').dependsOn as List == [PostgresCheckpointRestorer.BEAN_NAME]
		beanFactory.getBeanDefinition('otherBean').dependsOn == null
	}

	void "does nothing when schema initializing beans are not defined"() {
		given:
		DefaultListableBeanFactory beanFactory = new DefaultListableBeanFactory()

		when:
		restoreBeforeSchemaInitializationPostProcessor.postProcessBeanFactory(beanFactory)

		then:
		beanFactory.beanDefinitionCount == 0
	}

}
