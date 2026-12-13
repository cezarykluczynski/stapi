package com.cezarykluczynski.stapi.etl.trading_card.creation.configuration

import com.cezarykluczynski.stapi.etl.configuration.job.service.StepCompletenessDecider
import com.cezarykluczynski.stapi.etl.trading_card.creation.dto.TradingCardSetSnapshot
import com.cezarykluczynski.stapi.etl.trading_card.creation.processor.TradingCardSetReader
import com.cezarykluczynski.stapi.etl.trading_card.creation.service.TradingCardSnapshotProvider
import com.cezarykluczynski.stapi.etl.util.constant.JobName
import com.cezarykluczynski.stapi.etl.util.constant.StepName
import spock.lang.Specification

class TradingCardCreationConfigurationTest extends Specification {

	private TradingCardSnapshotProvider tradingCardSnapshotProviderMock

	private StepCompletenessDecider stepCompletenessDeciderMock

	private TradingCardCreationConfiguration tradingCardCreationConfiguration

	void setup() {
		tradingCardSnapshotProviderMock = Mock()
		stepCompletenessDeciderMock = Mock()
		tradingCardCreationConfiguration = new TradingCardCreationConfiguration(
				tradingCardSnapshotProvider: tradingCardSnapshotProviderMock,
				stepCompletenessDecider: stepCompletenessDeciderMock)
	}

	void "TradingCardSetReader is created with all trading card sets from snapshot when step is not completed"() {
		given:
		TradingCardSetSnapshot tradingCardSetSnapshot = new TradingCardSetSnapshot()

		when:
		TradingCardSetReader tradingCardSetReader = tradingCardCreationConfiguration.tradingCardReader()

		then:
		1 * stepCompletenessDeciderMock.isStepComplete(JobName.JOB_CREATE, StepName.CREATE_TRADING_CARDS) >> false
		1 * tradingCardSnapshotProviderMock.tradingCardSets >> [tradingCardSetSnapshot]
		0 * _
		tradingCardSetReader.read() == tradingCardSetSnapshot
		tradingCardSetReader.read() == null
	}

	void "TradingCardSetReader is created with no trading card sets when step is completed"() {
		when:
		TradingCardSetReader tradingCardSetReader = tradingCardCreationConfiguration.tradingCardReader()

		then:
		1 * stepCompletenessDeciderMock.isStepComplete(JobName.JOB_CREATE, StepName.CREATE_TRADING_CARDS) >> true
		0 * _
		tradingCardSetReader.read() == null
	}

}
