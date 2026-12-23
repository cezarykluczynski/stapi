package com.cezarykluczynski.stapi.etl.template.video.processor;

import com.cezarykluczynski.stapi.etl.common.dto.EnrichablePair;
import com.cezarykluczynski.stapi.etl.common.dto.FixedValueHolder;
import com.cezarykluczynski.stapi.etl.common.processor.ItemEnrichingProcessor;
import com.cezarykluczynski.stapi.etl.mediawiki.dto.Page;
import com.cezarykluczynski.stapi.etl.template.common.dto.datetime.YearRange;
import com.cezarykluczynski.stapi.etl.template.video.dto.VideoTemplate;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class VideoTemplateYearsEnrichingProcessor implements ItemEnrichingProcessor<EnrichablePair<Page, VideoTemplate>> {

	private final VideoReleaseYearsFixedValueProvider videoReleaseYearsFixedValueProvider;

	@Override
	public void enrich(EnrichablePair<Page, VideoTemplate> enrichablePair) throws Exception {
		VideoTemplate videoTemplate = enrichablePair.getOutput();
		FixedValueHolder<YearRange> yearsFixedValueHolder = videoReleaseYearsFixedValueProvider
				.getSearchedValue(enrichablePair.getInput().getTitle());
		if (yearsFixedValueHolder.isFound()) {
			videoTemplate.setYearFrom(yearsFixedValueHolder.getValue().getYearFrom());
			videoTemplate.setYearTo(yearsFixedValueHolder.getValue().getYearTo());
		}
	}

}
