package com.cezarykluczynski.stapi.etl.book_series.link.configuration;

import com.cezarykluczynski.stapi.etl.book_series.link.processor.BookSeriesLinkReader;
import com.cezarykluczynski.stapi.etl.configuration.job.properties.StepsProperties;
import com.cezarykluczynski.stapi.model.book_series.repository.BookSeriesRepository;
import jakarta.inject.Inject;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.domain.Sort;

@Configuration
public class BookSeriesLinkConfiguration {

	@Inject
	private BookSeriesRepository bookSeriesRepository;

	@Inject
	private StepsProperties stepsProperties;

	@Bean
	public BookSeriesLinkReader bookSeriesLinkReader() throws Exception {
		BookSeriesLinkReader bookSeriesLinkReader = new BookSeriesLinkReader(bookSeriesRepository);
		bookSeriesLinkReader.setPageSize(stepsProperties.getLinkBookSeries().getCommitInterval());
		bookSeriesLinkReader.setSort(Sort.by(Sort.Direction.ASC, "id"));
		bookSeriesLinkReader.setMethodName("findAll");
		bookSeriesLinkReader.afterPropertiesSet();
		return bookSeriesLinkReader;
	}

}
