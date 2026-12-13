package com.cezarykluczynski.stapi.etl.trading_card.creation.processor

import com.cezarykluczynski.stapi.etl.country.dto.CountryDTO
import com.cezarykluczynski.stapi.etl.country.service.CountryFactory
import com.cezarykluczynski.stapi.etl.trading_card.creation.dto.TradingCardDeckSnapshot
import com.cezarykluczynski.stapi.etl.trading_card.creation.dto.TradingCardSetSnapshot
import com.cezarykluczynski.stapi.etl.trading_card.creation.dto.TradingCardSnapshot
import com.cezarykluczynski.stapi.etl.trading_card.creation.service.TradingCardSnapshotProvider
import com.cezarykluczynski.stapi.model.company.entity.Company
import com.cezarykluczynski.stapi.model.company.repository.CompanyRepository
import com.cezarykluczynski.stapi.model.country.entity.Country
import com.cezarykluczynski.stapi.model.trading_card.entity.TradingCard
import com.cezarykluczynski.stapi.model.trading_card_deck.entity.TradingCardDeck
import com.cezarykluczynski.stapi.model.trading_card_set.entity.TradingCardSet
import com.cezarykluczynski.stapi.model.trading_card_set.entity.enums.ProductionRunUnit
import spock.lang.Specification

class TradingCardSetProcessorTest extends Specification {

	private static final String SET_UID = 'TCS00000001650'
	private static final String SET_NAME = '2009 Star Trek: The Original Series'
	private static final String DECK_1_UID = 'TCD00000165001'
	private static final String DECK_2_UID = 'TCD00000165002'
	private static final String COMPANY_UID = 'COMA0000100485'
	private static final String MISSING_COMPANY_UID = 'COMA0000000001'

	private TradingCardSnapshotProvider tradingCardSnapshotProviderMock

	private CompanyRepository companyRepositoryMock

	private CountryFactory countryFactoryMock

	private TradingCardSetProcessor tradingCardSetProcessor

	void setup() {
		tradingCardSnapshotProviderMock = Mock()
		companyRepositoryMock = Mock()
		countryFactoryMock = Mock()
		tradingCardSetProcessor = new TradingCardSetProcessor(tradingCardSnapshotProviderMock, companyRepositoryMock, countryFactoryMock)
	}

	void "creates trading card set with manufacturers, countries, decks and cards from snapshot"() {
		given:
		TradingCardSetSnapshot tradingCardSetSnapshot = new TradingCardSetSnapshot(
				uid: SET_UID,
				name: SET_NAME,
				releaseYear: 2009,
				releaseMonth: 8,
				releaseDay: 12,
				cardsPerPack: 5,
				packsPerBox: 24,
				boxesPerCase: 10,
				productionRun: 8000,
				productionRunUnit: ProductionRunUnit.BOX,
				cardWidth: 2.5d,
				cardHeight: 3.5d,
				manufacturers: [
						new TradingCardSetSnapshot.ManufacturerSnapshot(uid: COMPANY_UID, name: 'Rittenhouse Archives'),
						new TradingCardSetSnapshot.ManufacturerSnapshot(uid: MISSING_COMPANY_UID, name: 'Gone Company')],
				countriesOfOrigin: [new TradingCardSetSnapshot.CountrySnapshot(code: 'US', name: 'United States of America')])
		Company company = new Company(uid: COMPANY_UID)
		Country country = new Country(uid: 'CU0000000000US')
		TradingCardDeckSnapshot deck1Snapshot = new TradingCardDeckSnapshot(uid: DECK_1_UID, name: 'Base Set', frequency: '1:1')
		TradingCardDeckSnapshot deck2Snapshot = new TradingCardDeckSnapshot(uid: DECK_2_UID, name: 'Autographs')
		TradingCardSnapshot card1Snapshot = new TradingCardSnapshot(uid: 'TC1', name: 'Kirk', number: '1', releaseYear: 2009,
				productionRun: 500)
		TradingCardSnapshot card2Snapshot = new TradingCardSnapshot(uid: 'TC2', name: 'Spock', number: '2')
		TradingCardSnapshot card3Snapshot = new TradingCardSnapshot(uid: 'TC3', name: 'Majel Barrett', number: 'M7')

		when:
		TradingCardSet tradingCardSet = tradingCardSetProcessor.process(tradingCardSetSnapshot)

		then:
		1 * companyRepositoryMock.findByUid(COMPANY_UID) >> Optional.of(company)
		1 * companyRepositoryMock.findByUid(MISSING_COMPANY_UID) >> Optional.empty()
		1 * countryFactoryMock.create(CountryDTO.of('United States of America', 'US')) >> country
		1 * tradingCardSnapshotProviderMock.getTradingCardDecks(SET_UID) >> [deck1Snapshot, deck2Snapshot]
		1 * tradingCardSnapshotProviderMock.getTradingCards(DECK_1_UID) >> [card1Snapshot, card2Snapshot]
		1 * tradingCardSnapshotProviderMock.getTradingCards(DECK_2_UID) >> [card3Snapshot]
		0 * _
		tradingCardSet.uid == SET_UID
		tradingCardSet.name == SET_NAME
		tradingCardSet.releaseYear == 2009
		tradingCardSet.releaseMonth == 8
		tradingCardSet.releaseDay == 12
		tradingCardSet.cardsPerPack == 5
		tradingCardSet.packsPerBox == 24
		tradingCardSet.boxesPerCase == 10
		tradingCardSet.productionRun == 8000
		tradingCardSet.productionRunUnit == ProductionRunUnit.BOX
		tradingCardSet.cardWidth == 2.5d
		tradingCardSet.cardHeight == 3.5d
		tradingCardSet.manufacturers == [company] as Set
		tradingCardSet.countriesOfOrigin == [country] as Set
		tradingCardSet.tradingCardDecks.size() == 2
		tradingCardSet.tradingCards.size() == 3

		TradingCardDeck deck1 = tradingCardSet.tradingCardDecks.find { it.uid == DECK_1_UID }
		deck1.name == 'Base Set'
		deck1.frequency == '1:1'
		deck1.tradingCardSet == tradingCardSet
		deck1.tradingCards*.uid as Set == ['TC1', 'TC2'] as Set
		TradingCardDeck deck2 = tradingCardSet.tradingCardDecks.find { it.uid == DECK_2_UID }
		deck2.frequency == null
		deck2.tradingCards*.uid == ['TC3']

		TradingCard card1 = tradingCardSet.tradingCards.find { it.uid == 'TC1' }
		card1.name == 'Kirk'
		card1.number == '1'
		card1.releaseYear == 2009
		card1.productionRun == 500
		card1.tradingCardSet == tradingCardSet
		card1.tradingCardDeck == deck1
		tradingCardSet.tradingCards.find { it.uid == 'TC3' }.tradingCardDeck == deck2
	}

	void "creates trading card set without manufacturers, countries and decks"() {
		given:
		TradingCardSetSnapshot tradingCardSetSnapshot = new TradingCardSetSnapshot(uid: SET_UID, name: SET_NAME)

		when:
		TradingCardSet tradingCardSet = tradingCardSetProcessor.process(tradingCardSetSnapshot)

		then:
		1 * tradingCardSnapshotProviderMock.getTradingCardDecks(SET_UID) >> []
		0 * _
		tradingCardSet.uid == SET_UID
		tradingCardSet.manufacturers.empty
		tradingCardSet.countriesOfOrigin.empty
		tradingCardSet.tradingCardDecks.empty
		tradingCardSet.tradingCards.empty
	}

}
