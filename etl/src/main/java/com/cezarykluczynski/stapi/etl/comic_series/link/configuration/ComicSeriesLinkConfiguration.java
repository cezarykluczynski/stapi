package com.cezarykluczynski.stapi.etl.comic_series.link.configuration;

import com.cezarykluczynski.stapi.etl.comic_series.link.processor.ComicSeriesLinkReader;
import com.cezarykluczynski.stapi.etl.configuration.job.properties.StepsProperties;
import com.cezarykluczynski.stapi.model.comic_series.repository.ComicSeriesRepository;
import jakarta.inject.Inject;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.domain.Sort;

@Configuration
public class ComicSeriesLinkConfiguration {

	@Inject
	private ComicSeriesRepository comicSeriesRepository;

	@Inject
	private StepsProperties stepsProperties;

	@Bean
	public ComicSeriesLinkReader comicSeriesLinkReader() throws Exception {
		ComicSeriesLinkReader comicSeriesLinkReader = new ComicSeriesLinkReader(comicSeriesRepository);
		comicSeriesLinkReader.setPageSize(stepsProperties.getLinkComicSeries().getCommitInterval());
		comicSeriesLinkReader.setSort(Sort.by(Sort.Direction.ASC, "id"));
		comicSeriesLinkReader.setMethodName("findAll");
		comicSeriesLinkReader.afterPropertiesSet();
		return comicSeriesLinkReader;
	}

}
