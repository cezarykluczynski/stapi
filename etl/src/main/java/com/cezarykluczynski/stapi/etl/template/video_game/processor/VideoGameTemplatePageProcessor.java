package com.cezarykluczynski.stapi.etl.template.video_game.processor;

import com.cezarykluczynski.stapi.etl.common.dto.EnrichablePair;
import com.cezarykluczynski.stapi.etl.common.dto.FixedValueHolder;
import com.cezarykluczynski.stapi.etl.common.service.PageBindingService;
import com.cezarykluczynski.stapi.etl.mediawiki.dto.Page;
import com.cezarykluczynski.stapi.etl.mediawiki.dto.Template;
import com.cezarykluczynski.stapi.etl.template.common.dto.datetime.StardateYearDTO;
import com.cezarykluczynski.stapi.etl.template.service.TemplateFinder;
import com.cezarykluczynski.stapi.etl.template.video_game.dto.VideoGameTemplate;
import com.cezarykluczynski.stapi.etl.util.TitleUtil;
import com.cezarykluczynski.stapi.etl.video_game.creation.service.VideoGamePageFilter;
import com.cezarykluczynski.stapi.util.constant.TemplateTitle;
import lombok.extern.slf4j.Slf4j;
import org.springframework.batch.infrastructure.item.ItemProcessor;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
@Slf4j
public class VideoGameTemplatePageProcessor implements ItemProcessor<Page, VideoGameTemplate> {

	private final VideoGamePageFilter videoGamePageFilter;

	private final TemplateFinder templateFinder;

	private final PageBindingService pageBindingService;

	private final VideoGameTemplateCompositeEnrichingProcessor videoGameTemplateCompositeEnrichingProcessor;

	private final VideoGameStardateYearFixedValueProvider videoGameStardateYearFixedValueProvider;

	public VideoGameTemplatePageProcessor(VideoGamePageFilter videoGamePageFilter, TemplateFinder templateFinder,
			PageBindingService pageBindingService, VideoGameTemplateCompositeEnrichingProcessor videoGameTemplateCompositeEnrichingProcessor,
			VideoGameStardateYearFixedValueProvider videoGameStardateYearFixedValueProvider) {
		this.videoGamePageFilter = videoGamePageFilter;
		this.templateFinder = templateFinder;
		this.pageBindingService = pageBindingService;
		this.videoGameTemplateCompositeEnrichingProcessor = videoGameTemplateCompositeEnrichingProcessor;
		this.videoGameStardateYearFixedValueProvider = videoGameStardateYearFixedValueProvider;
	}

	@Override
	public VideoGameTemplate process(Page item) throws Exception {
		if (videoGamePageFilter.shouldBeFilteredOut(item)) {
			return null;
		}

		Optional<Template> templateOptional = templateFinder.findTemplate(item, TemplateTitle.SIDEBAR_VIDEOGAME);

		if (!templateOptional.isPresent()) {
			log.info("Could not find template {} on page \"{}\"", TemplateTitle.SIDEBAR_VIDEOGAME, item.getTitle());
			return null;
		}

		VideoGameTemplate videoGameTemplate = new VideoGameTemplate();
		videoGameTemplate.setTitle(TitleUtil.getNameFromTitle(item.getTitle()));
		videoGameTemplate.setPage(pageBindingService.fromPageToPageEntity(item));

		videoGameTemplateCompositeEnrichingProcessor.enrich(EnrichablePair.of(templateOptional.get(), videoGameTemplate));
		setFixedStardatesAndYears(item, videoGameTemplate);

		return videoGameTemplate;
	}

	private void setFixedStardatesAndYears(Page page, VideoGameTemplate videoGameTemplate) {
		FixedValueHolder<StardateYearDTO> fixedValueHolder = videoGameStardateYearFixedValueProvider.getSearchedValue(page.getTitle());
		if (fixedValueHolder.isFound()) {
			StardateYearDTO stardateYearDTO = fixedValueHolder.getValue();
			videoGameTemplate.setStardateFrom(stardateYearDTO.getStardateFrom());
			videoGameTemplate.setStardateTo(stardateYearDTO.getStardateTo());
			videoGameTemplate.setYearFrom(stardateYearDTO.getYearFrom());
			videoGameTemplate.setYearTo(stardateYearDTO.getYearTo());
		}
	}

}
