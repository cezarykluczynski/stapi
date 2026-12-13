package com.cezarykluczynski.stapi.etl.trading_card.creation.dto;

import lombok.Data;

@Data
public class TradingCardDeckSnapshot {

	private String uid;

	private String tradingCardSetUid;

	private String name;

	private String frequency;

}
