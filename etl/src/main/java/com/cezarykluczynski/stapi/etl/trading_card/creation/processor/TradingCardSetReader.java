package com.cezarykluczynski.stapi.etl.trading_card.creation.processor;

import com.cezarykluczynski.stapi.etl.trading_card.creation.dto.TradingCardSetSnapshot;
import lombok.extern.slf4j.Slf4j;
import org.springframework.batch.infrastructure.item.support.ListItemReader;

import java.util.List;

@Slf4j
public class TradingCardSetReader extends ListItemReader<TradingCardSetSnapshot> {

	public TradingCardSetReader(List<TradingCardSetSnapshot> list) {
		super(list);
		log.info("Initial size of trading card sets list: {}", list.size());
	}

}
