package com.cezarykluczynski.stapi.etl.trading_card.creation.dto;

import com.cezarykluczynski.stapi.model.trading_card_set.entity.enums.ProductionRunUnit;
import com.google.common.collect.Lists;
import lombok.Data;

import java.util.List;

@Data
public class TradingCardSetSnapshot {

	private String uid;

	private String name;

	private Integer releaseYear;

	private Integer releaseMonth;

	private Integer releaseDay;

	private Integer cardsPerPack;

	private Integer packsPerBox;

	private Integer boxesPerCase;

	private Integer productionRun;

	private ProductionRunUnit productionRunUnit;

	private Double cardWidth;

	private Double cardHeight;

	private List<ManufacturerSnapshot> manufacturers = Lists.newArrayList();

	private List<CountrySnapshot> countriesOfOrigin = Lists.newArrayList();

	@Data
	public static class ManufacturerSnapshot {

		private String uid;

		private String name;

	}

	@Data
	public static class CountrySnapshot {

		private String code;

		private String name;

	}

}
