package com.cezarykluczynski.stapi.etl.occupation.creation.processor;

import com.cezarykluczynski.stapi.etl.common.processor.CategoryTitlesExtractingProcessor;
import com.cezarykluczynski.stapi.etl.common.service.PageBindingService;
import com.cezarykluczynski.stapi.etl.mediawiki.dto.CategoryHeader;
import com.cezarykluczynski.stapi.etl.mediawiki.dto.Page;
import com.cezarykluczynski.stapi.etl.mediawiki.dto.PageHeader;
import com.cezarykluczynski.stapi.etl.occupation.creation.service.OccupationPageFilter;
import com.cezarykluczynski.stapi.etl.util.TitleUtil;
import com.cezarykluczynski.stapi.etl.util.constant.CategoryTitle;
import com.cezarykluczynski.stapi.model.common.service.UidGenerator;
import com.cezarykluczynski.stapi.model.occupation.entity.Occupation;
import org.springframework.batch.infrastructure.item.ItemProcessor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class OccupationPageProcessor implements ItemProcessor<Page, Occupation> {

	private final OccupationPageFilter occupationPageFilter;

	private final PageBindingService pageBindingService;

	private final UidGenerator uidGenerator;

	private final CategoryTitlesExtractingProcessor categoryTitlesExtractingProcessor;

	public OccupationPageProcessor(OccupationPageFilter occupationPageFilter, PageBindingService pageBindingService, UidGenerator uidGenerator,
			CategoryTitlesExtractingProcessor categoryTitlesExtractingProcessor) {
		this.occupationPageFilter = occupationPageFilter;
		this.pageBindingService = pageBindingService;
		this.uidGenerator = uidGenerator;
		this.categoryTitlesExtractingProcessor = categoryTitlesExtractingProcessor;
	}

	@Override
	public Occupation process(Page item) throws Exception {
		if (occupationPageFilter.shouldBeFilteredOut(item)) {
			return null;
		}

		Occupation occupation = new Occupation();
		String title = item.getTitle();
		List<CategoryHeader> categories = item.getCategories();
		if (!item.getRedirectPath().isEmpty()) {
			// like "Dentist", which redirects to "Dentistry"; only the former is in categories for occupations
			PageHeader redirect = item.getRedirectPath().getLast();
			title = redirect.getTitle();
			categories = redirect.getCategories();
		}
		occupation.setName(TitleUtil.getNameFromTitle(title));

		occupation.setPage(pageBindingService.fromPageToPageEntity(item));
		occupation.setUid(uidGenerator.generateFromPage(occupation.getPage(), Occupation.class));

		List<String> categoryTitleList = categoryTitlesExtractingProcessor.process(categories);

		occupation.setArtsOccupation(categoryTitleList.contains(CategoryTitle.ARTS_OCCUPATIONS));
		occupation.setCommunicationOccupation(categoryTitleList.contains(CategoryTitle.COMMUNICATION_OCCUPATIONS));
		occupation.setEconomicOccupation(categoryTitleList.contains(CategoryTitle.ECONOMIC_OCCUPATIONS));
		occupation.setEducationOccupation(categoryTitleList.contains(CategoryTitle.EDUCATION_OCCUPATIONS));
		occupation.setEntertainmentOccupation(categoryTitleList.contains(CategoryTitle.ENTERTAINMENT_OCCUPATIONS));
		occupation.setIllegalOccupation(categoryTitleList.contains(CategoryTitle.ILLEGAL_OCCUPATIONS));
		occupation.setLegalOccupation(categoryTitleList.contains(CategoryTitle.LEGAL_OCCUPATIONS));
		occupation.setMedicalOccupation(categoryTitleList.contains(CategoryTitle.MEDICAL_OCCUPATIONS));
		occupation.setScientificOccupation(categoryTitleList.contains(CategoryTitle.SCIENTIFIC_OCCUPATIONS));
		occupation.setSportsOccupation(categoryTitleList.contains(CategoryTitle.SPORTS_OCCUPATIONS));
		occupation.setVictualOccupation(categoryTitleList.contains(CategoryTitle.VICTUAL_OCCUPATIONS));

		return occupation;
	}

}
