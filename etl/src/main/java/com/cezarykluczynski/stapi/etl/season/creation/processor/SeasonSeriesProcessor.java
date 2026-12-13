package com.cezarykluczynski.stapi.etl.season.creation.processor;

import com.cezarykluczynski.stapi.model.series.entity.Series;
import com.cezarykluczynski.stapi.model.series.repository.SeriesRepository;
import com.cezarykluczynski.stapi.util.exception.StapiRuntimeException;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.batch.infrastructure.item.ItemProcessor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class SeasonSeriesProcessor implements ItemProcessor<String, Series> {

	private final SeriesRepository seriesRepository;
	private final SeasonSeriesAbbreviationFixer seasonSeriesAbbreviationFixer;

	@Override
	public Series process(String item) throws Exception {
		String abbreviation = StringUtils.substringBefore(item, " ");
		abbreviation = seasonSeriesAbbreviationFixer.fix(abbreviation);
		Optional<Series> seriesOptional = seriesRepository.findByAbbreviation(abbreviation);

		if (seriesOptional.isPresent()) {
			return seriesOptional.get();
		} else {
			final List<Series> series = seriesRepository.findAll();
			for (Series singleSeries : series) {
				final String singleSeriesTitle = singleSeries.getTitle();
				if (item.startsWith(singleSeriesTitle)) {
					return singleSeries;
				}
			}
			throw new StapiRuntimeException(String.format("Could not get series for page %s using abbreviation %s", item, abbreviation));
		}
	}

}
