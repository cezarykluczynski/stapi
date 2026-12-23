package com.cezarykluczynski.stapi.etl.template.video.processor

import com.cezarykluczynski.stapi.etl.common.dto.EnrichablePair
import com.cezarykluczynski.stapi.etl.common.dto.FixedValueHolder
import com.cezarykluczynski.stapi.etl.mediawiki.dto.Page
import com.cezarykluczynski.stapi.etl.template.common.dto.datetime.YearRange
import com.cezarykluczynski.stapi.etl.template.video.dto.VideoTemplate
import spock.lang.Specification

class VideoTemplateYearsEnrichingProcessorTest extends Specification {

	private static final String TITLE = 'TITLE'

	private VideoReleaseYearsFixedValueProvider videoReleaseYearsFixedValueProviderMock

	private VideoTemplateYearsEnrichingProcessor videoTemplateYearsEnrichingProcessor

	void setup() {
		videoReleaseYearsFixedValueProviderMock = Mock()
		videoTemplateYearsEnrichingProcessor = new VideoTemplateYearsEnrichingProcessor(videoReleaseYearsFixedValueProviderMock)
	}

	void "sets years when fixed value is found"() {
		given:
		VideoTemplate videoTemplate = new VideoTemplate()

		when:
		videoTemplateYearsEnrichingProcessor.enrich(EnrichablePair.of(new Page(title: TITLE), videoTemplate))

		then:
		1 * videoReleaseYearsFixedValueProviderMock.getSearchedValue(TITLE) >> FixedValueHolder.found(YearRange.of(2151, 2152))
		0 * _
		videoTemplate.yearFrom == 2151
		videoTemplate.yearTo == 2152
	}

	void "keeps years when fixed value is not found"() {
		given:
		VideoTemplate videoTemplate = new VideoTemplate(yearFrom: 2369, yearTo: 2370)

		when:
		videoTemplateYearsEnrichingProcessor.enrich(EnrichablePair.of(new Page(title: TITLE), videoTemplate))

		then:
		1 * videoReleaseYearsFixedValueProviderMock.getSearchedValue(TITLE) >> FixedValueHolder.of(false, null)
		0 * _
		videoTemplate.yearFrom == 2369
		videoTemplate.yearTo == 2370
	}

}
