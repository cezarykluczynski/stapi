package com.cezarykluczynski.stapi.etl.book_series.link.processor;

import com.cezarykluczynski.stapi.model.book_series.entity.BookSeries;
import com.cezarykluczynski.stapi.model.book_series.repository.BookSeriesRepository;
import org.springframework.batch.infrastructure.item.data.RepositoryItemReader;

public class BookSeriesLinkReader extends RepositoryItemReader<BookSeries> {

	public BookSeriesLinkReader(BookSeriesRepository bookSeriesRepository) {
		super(bookSeriesRepository);
	}

}
