package com.cezarykluczynski.stapi.etl.series.creation.processor

import com.cezarykluczynski.stapi.etl.common.dto.FixedValueHolder
import com.cezarykluczynski.stapi.etl.series.creation.dto.SeriesEpisodeStatisticsDTO
import spock.lang.Specification

class SeriesEpisodeStatisticsFixedValueProviderTest extends Specification {

	private SeriesEpisodeStatisticsFixedValueProvider seriesEpisodeStatisticsFixedValueProvider

	void setup() {
		seriesEpisodeStatisticsFixedValueProvider = new SeriesEpisodeStatisticsFixedValueProvider()
	}

	void "gets fixed value holder when series is found"() {
		when:
		FixedValueHolder<SeriesEpisodeStatisticsDTO> seriesEpisodeStatisticsDTOFixedValueHolder =
				seriesEpisodeStatisticsFixedValueProvider.getSearchedValue('TNG')

		then:
		seriesEpisodeStatisticsDTOFixedValueHolder.found
		seriesEpisodeStatisticsDTOFixedValueHolder.value.seasonsCount == 7
		seriesEpisodeStatisticsDTOFixedValueHolder.value.episodesCount == 176
		seriesEpisodeStatisticsDTOFixedValueHolder.value.featureLengthEpisodesCount == 2
	}

	void "gets final statistics of a series that ended after 2023"() {
		when:
		FixedValueHolder<SeriesEpisodeStatisticsDTO> seriesEpisodeStatisticsDTOFixedValueHolder =
				seriesEpisodeStatisticsFixedValueProvider.getSearchedValue('PRO')

		then:
		seriesEpisodeStatisticsDTOFixedValueHolder.found
		seriesEpisodeStatisticsDTOFixedValueHolder.value.seasonsCount == 2
		seriesEpisodeStatisticsDTOFixedValueHolder.value.episodesCount == 39
		seriesEpisodeStatisticsDTOFixedValueHolder.value.featureLengthEpisodesCount == 1
	}

	void "does not get fixed value holder for a running series"() {
		expect:
		!seriesEpisodeStatisticsFixedValueProvider.getSearchedValue('SNW').found
	}

	void "gets fixed value holder when series is not found"() {
		when:
		FixedValueHolder<SeriesEpisodeStatisticsDTO> seriesEpisodeStatisticsDTOFixedValueHolder =
				seriesEpisodeStatisticsFixedValueProvider.getSearchedValue('NOT_AN_ABBREVIATION')

		then:
		!seriesEpisodeStatisticsDTOFixedValueHolder.found
		seriesEpisodeStatisticsDTOFixedValueHolder.value == null
	}

}
