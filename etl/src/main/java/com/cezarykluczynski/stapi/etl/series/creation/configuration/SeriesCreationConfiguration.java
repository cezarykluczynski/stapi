package com.cezarykluczynski.stapi.etl.series.creation.configuration;

import com.cezarykluczynski.stapi.etl.configuration.job.service.StepCompletenessDecider;
import com.cezarykluczynski.stapi.etl.mediawiki.api.CategoryApi;
import com.cezarykluczynski.stapi.etl.mediawiki.api.enums.MediaWikiSource;
import com.cezarykluczynski.stapi.etl.mediawiki.dto.PageHeader;
import com.cezarykluczynski.stapi.etl.series.creation.processor.SeriesReader;
import com.cezarykluczynski.stapi.etl.util.SortingUtil;
import com.cezarykluczynski.stapi.etl.util.constant.CategoryTitle;
import com.cezarykluczynski.stapi.etl.util.constant.JobName;
import com.cezarykluczynski.stapi.etl.util.constant.StepName;
import com.google.common.collect.Lists;
import jakarta.inject.Inject;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.DependsOn;

import java.util.List;

@Configuration
public class SeriesCreationConfiguration {

	@Inject
	private CategoryApi categoryApi;

	@Inject
	private StepCompletenessDecider stepCompletenessDecider;

	@Bean
	@DependsOn("batchDataSourceInitializer")
	public SeriesReader seriesReader() {
		List<PageHeader> pageHeaderList = Lists.newArrayList();

		if (!stepCompletenessDecider.isStepComplete(JobName.JOB_CREATE, StepName.CREATE_SERIES)) {
			// Category:Star Trek series only holds subcategories now; seasons, podcasts and undeveloped projects are not wanted
			pageHeaderList.addAll(categoryApi.getPages(CategoryTitle.STAR_TREK_MAIN_SERIES, MediaWikiSource.MEMORY_ALPHA_EN));
			pageHeaderList.addAll(categoryApi.getPages(CategoryTitle.STAR_TREK_SHORT_SERIES, MediaWikiSource.MEMORY_ALPHA_EN));
			pageHeaderList.addAll(categoryApi.getPages(CategoryTitle.STAR_TREK_COMPANION_SERIES, MediaWikiSource.MEMORY_ALPHA_EN));
		}

		return new SeriesReader(SortingUtil.sortedUnique(pageHeaderList));
	}

}
