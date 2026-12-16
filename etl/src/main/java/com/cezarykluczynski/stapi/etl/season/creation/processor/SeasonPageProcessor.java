package com.cezarykluczynski.stapi.etl.season.creation.processor;

import com.cezarykluczynski.stapi.etl.common.dto.FixedValueHolder;
import com.cezarykluczynski.stapi.etl.common.service.PageBindingService;
import com.cezarykluczynski.stapi.etl.mediawiki.dto.Page;
import com.cezarykluczynski.stapi.etl.mediawiki.dto.PageHeader;
import com.cezarykluczynski.stapi.model.common.service.UidGenerator;
import com.cezarykluczynski.stapi.model.season.entity.Season;
import com.cezarykluczynski.stapi.util.constant.PageTitle;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.batch.infrastructure.item.ItemProcessor;
import org.springframework.stereotype.Service;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class SeasonPageProcessor implements ItemProcessor<Page, Season> {

	private final SeasonPageFilter seasonPageFilter;

	private final UidGenerator uidGenerator;

	private final PageBindingService pageBindingService;

	private final SeasonSeriesProcessor seasonSeriesProcessor;

	private final SeasonNumberOfEpisodesFixedValueProvider seasonNumberOfEpisodesFixedValueProvider;

	private final SeasonNumberProcessor seasonNumberProcessor;

	private final SeasonNumberOfEpisodesProcessor seasonNumberOfEpisodesProcessor;

	@Override
	public Season process(Page item) throws Exception {
		if (seasonPageFilter.shouldBeFilteredOut(item)) {
			return null;
		}
		String pageTitle = item.getTitle();
		Season season = new Season();
		List<PageHeader> redirectPath = item.getRedirectPath();
		if (redirectPath != null && redirectPath.size() == 1) {
			// season without a page of its own, like "SCO Season 1", which redirects to the series page
			PageHeader pageHeader = redirectPath.get(0);
			pageTitle = pageHeader.getTitle();
			season.setPage(pageBindingService.fromPageHeaderToPageEntity(pageHeader));
		} else if (PageTitle.ST_SEASONS.equals(pageTitle)) {
			log.info("Skipping page {}, its seasons are read through redirects {}.", pageTitle, PageTitle.ST_SEASONS_LIST);
			return null;
		} else {
			season.setPage(pageBindingService.fromPageToPageEntity(item));
		}
		season.setTitle(pageTitle);
		season.setUid(uidGenerator.generateFromPage(season.getPage(), Season.class));
		season.setSeries(seasonSeriesProcessor.process(pageTitle));
		season.setSeasonNumber(seasonNumberProcessor.process(pageTitle));
		final FixedValueHolder<Integer> seasonNumberOfEpisodesFixedValue = seasonNumberOfEpisodesFixedValueProvider.getSearchedValue(pageTitle);
		if (seasonNumberOfEpisodesFixedValue.isFound()) {
			season.setNumberOfEpisodes(seasonNumberOfEpisodesFixedValue.getValue());
		} else {
			season.setNumberOfEpisodes(seasonNumberOfEpisodesProcessor.process(pageTitle));
		}

		season.setCompanionSeriesSeason(season.getSeries().getCompanionSeries());
		return season;
	}

}
