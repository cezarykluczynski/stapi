package com.cezarykluczynski.stapi.etl.food.creation.processor;

import com.cezarykluczynski.stapi.etl.common.processor.CategoryTitlesExtractingProcessor;
import com.cezarykluczynski.stapi.etl.common.service.PageBindingService;
import com.cezarykluczynski.stapi.etl.food.creation.service.FoodPageFilter;
import com.cezarykluczynski.stapi.etl.mediawiki.dto.Page;
import com.cezarykluczynski.stapi.etl.util.TitleUtil;
import com.cezarykluczynski.stapi.etl.util.constant.CategoryTitle;
import com.cezarykluczynski.stapi.model.common.service.UidGenerator;
import com.cezarykluczynski.stapi.model.food.entity.Food;
import com.cezarykluczynski.stapi.util.constant.PageTitle;
import com.cezarykluczynski.stapi.util.tool.StringUtil;
import com.google.common.collect.Lists;
import org.springframework.batch.infrastructure.item.ItemProcessor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class FoodPageProcessor implements ItemProcessor<Page, Food> {

	private static final List<String> VALID_BRACKET_SUFFIXES = Lists.newArrayList(" (Vulcan)");
	// pastries are not all desserts, like "Meat pie", so they are not counted here
	private static final List<String> DESSERTS_CATEGORIES = Lists.newArrayList(CategoryTitle.DESSERTS, CategoryTitle.CAKES);
	private static final List<String> ALCOHOLIC_BEVERAGES_CATEGORIES = Lists.newArrayList(CategoryTitle.ALCOHOLIC_BEVERAGES,
			CategoryTitle.BEERS_AND_ALES, CategoryTitle.WHISKEYS, CategoryTitle.WINES);
	private static final List<String> BEVERAGES_CATEGORIES = Lists.newArrayList(CategoryTitle.BEVERAGES, CategoryTitle.EARTH_BEVERAGES,
			CategoryTitle.COFFEE);

	private final FoodPageFilter foodPageFilter;

	private final PageBindingService pageBindingService;

	private final UidGenerator uidGenerator;

	private final CategoryTitlesExtractingProcessor categoryTitlesExtractingProcessor;

	public FoodPageProcessor(FoodPageFilter foodPageFilter, PageBindingService pageBindingService, UidGenerator uidGenerator,
			CategoryTitlesExtractingProcessor categoryTitlesExtractingProcessor) {
		this.foodPageFilter = foodPageFilter;
		this.pageBindingService = pageBindingService;
		this.uidGenerator = uidGenerator;
		this.categoryTitlesExtractingProcessor = categoryTitlesExtractingProcessor;
	}

	@Override
	public Food process(Page item) throws Exception {
		if (foodPageFilter.shouldBeFilteredOut(item)) {
			return null;
		}

		Food food = new Food();
		food.setName(getName(item));

		food.setPage(pageBindingService.fromPageToPageEntity(item));
		food.setUid(uidGenerator.generateFromPage(food.getPage(), Food.class));

		List<String> categoryTitleList = categoryTitlesExtractingProcessor.process(item.getCategories());

		food.setEarthlyOrigin(StringUtil.anyStartsWithIgnoreCase(categoryTitleList, PageTitle.EARTH));
		food.setDessert(containsAny(categoryTitleList, DESSERTS_CATEGORIES));
		food.setFruit(categoryTitleList.contains(CategoryTitle.FRUITS));
		food.setHerbOrSpice(categoryTitleList.contains(CategoryTitle.HERBS_AND_SPICES)
				|| categoryTitleList.contains(CategoryTitle.EARTH_HERBS_AND_SPICES));
		food.setSauce(categoryTitleList.contains(CategoryTitle.SAUCES));
		food.setSoup(categoryTitleList.contains(CategoryTitle.SOUPS));
		food.setAlcoholicBeverage(containsAny(categoryTitleList, ALCOHOLIC_BEVERAGES_CATEGORIES));
		food.setJuice(categoryTitleList.contains(CategoryTitle.JUICES));
		food.setTea(categoryTitleList.contains(CategoryTitle.TEA));
		food.setBeverage(containsAny(categoryTitleList, BEVERAGES_CATEGORIES) || food.getAlcoholicBeverage() || food.getJuice() || food.getTea());

		return food;
	}

	private static boolean containsAny(List<String> categoryTitleList, List<String> wantedCategoryTitles) {
		return wantedCategoryTitles.stream().anyMatch(categoryTitleList::contains);
	}

	private String getName(Page item) {
		String pageTitle = item.getTitle();
		if (pageTitle != null && StringUtil.endsWithAny(pageTitle, VALID_BRACKET_SUFFIXES)) {
			return pageTitle;
		}
		return TitleUtil.getNameFromTitle(pageTitle);
	}

}
