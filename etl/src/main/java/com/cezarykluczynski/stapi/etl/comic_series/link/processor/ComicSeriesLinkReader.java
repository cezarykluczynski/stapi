package com.cezarykluczynski.stapi.etl.comic_series.link.processor;

import com.cezarykluczynski.stapi.model.comic_series.entity.ComicSeries;
import com.cezarykluczynski.stapi.model.comic_series.repository.ComicSeriesRepository;
import org.springframework.batch.infrastructure.item.data.RepositoryItemReader;

public class ComicSeriesLinkReader extends RepositoryItemReader<ComicSeries> {

	public ComicSeriesLinkReader(ComicSeriesRepository comicSeriesRepository) {
		super(comicSeriesRepository);
	}

}
