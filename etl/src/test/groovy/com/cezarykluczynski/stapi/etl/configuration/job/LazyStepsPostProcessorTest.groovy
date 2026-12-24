package com.cezarykluczynski.stapi.etl.configuration.job

import com.cezarykluczynski.stapi.etl.util.constant.StepName
import org.springframework.batch.core.step.Step
import org.springframework.batch.infrastructure.item.support.ListItemReader
import org.springframework.context.annotation.AnnotationConfigApplicationContext
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import spock.lang.Specification

class LazyStepsPostProcessorTest extends Specification {

	void "creates steps and readers on first use, and other beans at startup"() {
		when:
		AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext(LazyStepsPostProcessor, StepsConfiguration)

		then:
		!context.beanFactory.containsSingleton(StepName.CREATE_COMPANIES)
		!context.beanFactory.containsSingleton('companyReader')
		!context.beanFactory.containsSingleton(StepName.CREATE_SERIES)
		!context.beanFactory.containsSingleton('seriesReader')
		context.beanFactory.containsSingleton('otherBean')

		when:
		context.getBean(StepName.CREATE_COMPANIES, Step)

		then:
		context.beanFactory.containsSingleton(StepName.CREATE_COMPANIES)
		context.beanFactory.containsSingleton('companyReader')
		!context.beanFactory.containsSingleton(StepName.CREATE_SERIES)
		!context.beanFactory.containsSingleton('seriesReader')

		cleanup:
		context?.close()
	}

	void "does nothing when there are no steps"() {
		when:
		AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext(LazyStepsPostProcessor)

		then:
		context.beanFactory.containsSingleton('lazyStepsPostProcessor')

		cleanup:
		context?.close()
	}

	@Configuration
	static class StepsConfiguration {

		@Bean(name = StepName.CREATE_COMPANIES)
		Step stepCreateCompanies() {
			companyReader()
			createStep()
		}

		@Bean(name = StepName.CREATE_SERIES)
		Step stepCreateSeries() {
			seriesReader()
			createStep()
		}

		@Bean
		ListItemReader<String> companyReader() {
			new ListItemReader<>([])
		}

		@Bean
		ListItemReader<String> seriesReader() {
			new ListItemReader<>([])
		}

		@Bean
		Object otherBean() {
			new Object()
		}

		private static Step createStep() {
			{ stepExecution -> } as Step
		}

	}

}
