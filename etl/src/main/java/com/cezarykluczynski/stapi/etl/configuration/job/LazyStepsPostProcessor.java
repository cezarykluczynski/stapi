package com.cezarykluczynski.stapi.etl.configuration.job;

import com.cezarykluczynski.stapi.etl.util.constant.JobName;
import com.cezarykluczynski.stapi.etl.util.constant.StepNames;
import org.springframework.batch.infrastructure.item.ItemReader;
import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Stream;

/**
 * Creates each step and its reader only when {@link JobBuilder} gets to that step. Readers list wiki categories when they are created,
 * which for all steps takes about 25 minutes, and would be repeated for all remaining steps every time the ETL is resumed.
 */
@Component
public class LazyStepsPostProcessor implements BeanFactoryPostProcessor {

	private static final List<String> STEP_NAMES = StepNames.JOB_STEPS.get(JobName.JOB_CREATE);

	@Override
	public void postProcessBeanFactory(ConfigurableListableBeanFactory beanFactory) {
		// does not create any beans to find out their types
		String[] readerNames = beanFactory.getBeanNamesForType(ItemReader.class, true, false);
		Stream.concat(STEP_NAMES.stream(), Stream.of(readerNames))
				.filter(beanFactory::containsBeanDefinition)
				.forEach(beanName -> beanFactory.getBeanDefinition(beanName).setLazyInit(true));
	}

}
