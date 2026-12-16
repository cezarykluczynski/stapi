package com.cezarykluczynski.stapi.etl.season.creation.configuration;

import com.cezarykluczynski.stapi.etl.configuration.job.service.StepCompletenessDecider;
import com.cezarykluczynski.stapi.etl.mediawiki.api.CategoryApi;
import com.cezarykluczynski.stapi.etl.mediawiki.api.PageApi;
import com.cezarykluczynski.stapi.etl.mediawiki.api.enums.MediaWikiSource;
import com.cezarykluczynski.stapi.etl.mediawiki.dto.PageHeader;
import com.cezarykluczynski.stapi.etl.season.creation.processor.SeasonReader;
import com.cezarykluczynski.stapi.etl.util.SortingUtil;
import com.cezarykluczynski.stapi.etl.util.constant.CategoryTitle;
import com.cezarykluczynski.stapi.etl.util.constant.JobName;
import com.cezarykluczynski.stapi.etl.util.constant.StepName;
import com.cezarykluczynski.stapi.util.constant.PageTitle;
import com.google.common.collect.Lists;
import jakarta.inject.Inject;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.DependsOn;

import java.util.List;

@Configuration
public class SeasonCreationConfiguration {

	@Inject
	private CategoryApi categoryApi;

	@Inject
	private PageApi pageApi;

	@Inject
	private StepCompletenessDecider stepCompletenessDecider;

	@Bean
	@DependsOn("batchDataSourceInitializer")
	public SeasonReader seasonReader() {
		List<PageHeader> pageHeaderList = Lists.newArrayList();

		if (!stepCompletenessDecider.isStepComplete(JobName.JOB_CREATE, StepName.CREATE_SEASONS)) {
			pageHeaderList.addAll(categoryApi.getPages(CategoryTitle.STAR_TREK_MAIN_SERIES_SEASONS, MediaWikiSource.MEMORY_ALPHA_EN));
			pageHeaderList.addAll(categoryApi.getPages(CategoryTitle.STAR_TREK_SHORT_SERIES_SEASONS, MediaWikiSource.MEMORY_ALPHA_EN));
			pageHeaderList.addAll(categoryApi.getPages(CategoryTitle.STAR_TREK_COMPANION_SEASONS, MediaWikiSource.MEMORY_ALPHA_EN));
			pageHeaderList.addAll(pageApi.getPageHeaders(PageTitle.ST_SEASONS_LIST, MediaWikiSource.MEMORY_ALPHA_EN));
		}

		return new SeasonReader(SortingUtil.sortedUnique(pageHeaderList));
	}

}
