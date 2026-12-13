package com.cezarykluczynski.stapi.etl.trading_card.creation.configuration;

import com.cezarykluczynski.stapi.etl.configuration.job.service.StepCompletenessDecider;
import com.cezarykluczynski.stapi.etl.trading_card.creation.dto.TradingCardSetSnapshot;
import com.cezarykluczynski.stapi.etl.trading_card.creation.processor.TradingCardSetReader;
import com.cezarykluczynski.stapi.etl.trading_card.creation.service.TradingCardSnapshotProvider;
import com.cezarykluczynski.stapi.etl.util.constant.JobName;
import com.cezarykluczynski.stapi.etl.util.constant.StepName;
import com.google.common.collect.Lists;
import jakarta.inject.Inject;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.DependsOn;

import java.util.List;

@Configuration
public class TradingCardCreationConfiguration {

	@Inject
	private TradingCardSnapshotProvider tradingCardSnapshotProvider;

	@Inject
	private StepCompletenessDecider stepCompletenessDecider;

	@Bean
	@DependsOn("batchDataSourceInitializer")
	public TradingCardSetReader tradingCardReader() {
		List<TradingCardSetSnapshot> tradingCardSetList = Lists.newArrayList();

		if (!stepCompletenessDecider.isStepComplete(JobName.JOB_CREATE, StepName.CREATE_TRADING_CARDS)) {
			tradingCardSetList.addAll(tradingCardSnapshotProvider.getTradingCardSets());
		}

		return new TradingCardSetReader(tradingCardSetList);
	}

}
