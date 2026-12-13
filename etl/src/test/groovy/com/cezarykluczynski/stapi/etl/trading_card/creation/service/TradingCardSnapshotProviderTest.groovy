package com.cezarykluczynski.stapi.etl.trading_card.creation.service

import com.cezarykluczynski.stapi.etl.trading_card.creation.dto.TradingCardDeckSnapshot
import com.cezarykluczynski.stapi.etl.trading_card.creation.dto.TradingCardSetSnapshot
import com.cezarykluczynski.stapi.etl.trading_card.creation.dto.TradingCardSnapshot
import com.cezarykluczynski.stapi.model.trading_card_set.entity.enums.ProductionRunUnit
import com.cezarykluczynski.stapi.util.exception.StapiRuntimeException
import spock.lang.Specification
import tools.jackson.databind.ObjectMapper

class TradingCardSnapshotProviderTest extends Specification {

	private static final String SET_UID = 'TCS00000001650'
	private static final String DECK_UID = 'TCD00000165001'

	private ObjectMapper objectMapperMock

	void "loads the committed snapshot of the 2023-05 release"() {
		given:
		TradingCardSnapshotProvider tradingCardSnapshotProvider = new TradingCardSnapshotProvider(new ObjectMapper())

		when:
		List<TradingCardSetSnapshot> tradingCardSets = tradingCardSnapshotProvider.tradingCardSets
		List<TradingCardDeckSnapshot> tradingCardDecks = tradingCardSets
				.collectMany { tradingCardSnapshotProvider.getTradingCardDecks(it.uid) }
		List<TradingCardSnapshot> tradingCards = tradingCardDecks.collectMany { tradingCardSnapshotProvider.getTradingCards(it.uid) }
		TradingCardSetSnapshot tradingCardSet = tradingCardSets.find { it.uid == SET_UID }

		then:
		tradingCardSets.size() == 194
		tradingCardDecks.size() == 1009
		tradingCards.size() == 20879
		tradingCardSet.name == '2009 Star Trek: The Original Series'
		tradingCardSet.releaseYear == 2009
		tradingCardSet.releaseMonth == 8
		tradingCardSet.releaseDay == 12
		tradingCardSet.cardsPerPack == 5
		tradingCardSet.packsPerBox == 24
		tradingCardSet.boxesPerCase == null
		tradingCardSet.productionRun == 8000
		tradingCardSet.productionRunUnit == ProductionRunUnit.BOX
		tradingCardSet.cardWidth == 2.5d
		tradingCardSet.cardHeight == 3.5d
		tradingCardSet.manufacturers*.uid == ['COMA0000100485']
		tradingCardSet.countriesOfOrigin*.code == ['US']
		tradingCardSnapshotProvider.getTradingCardDecks(SET_UID).size() == 8
		tradingCardSnapshotProvider.getTradingCards(DECK_UID).find { it.uid == 'TC000000017421' }.number == 'M7'
	}

	void "returns empty lists for unknown UIDs"() {
		given:
		TradingCardSnapshotProvider tradingCardSnapshotProvider = new TradingCardSnapshotProvider(new ObjectMapper())

		expect:
		tradingCardSnapshotProvider.getTradingCardDecks('UNKNOWN').empty
		tradingCardSnapshotProvider.getTradingCards('UNKNOWN').empty
	}

	void "reads snapshot files only once"() {
		given:
		objectMapperMock = Mock()
		TradingCardSnapshotProvider tradingCardSnapshotProvider = new TradingCardSnapshotProvider(objectMapperMock)

		when:
		tradingCardSnapshotProvider.tradingCardSets
		tradingCardSnapshotProvider.getTradingCardDecks(SET_UID)
		tradingCardSnapshotProvider.getTradingCards(DECK_UID)

		then:
		1 * objectMapperMock.readValue(_ as InputStream, TradingCardSetSnapshot[]) >> ([new TradingCardSetSnapshot(uid: SET_UID)]
				as TradingCardSetSnapshot[])
		1 * objectMapperMock.readValue(_ as InputStream, TradingCardDeckSnapshot[]) >> ([new TradingCardDeckSnapshot(uid: DECK_UID,
				tradingCardSetUid: SET_UID)] as TradingCardDeckSnapshot[])
		1 * objectMapperMock.readValue(_ as InputStream, TradingCardSnapshot[]) >> ([new TradingCardSnapshot(tradingCardDeckUid: DECK_UID)]
				as TradingCardSnapshot[])
		0 * _
	}

	void "throws exception when deck references unknown set"() {
		given:
		objectMapperMock = Mock()
		TradingCardSnapshotProvider tradingCardSnapshotProvider = new TradingCardSnapshotProvider(objectMapperMock)

		when:
		tradingCardSnapshotProvider.tradingCardSets

		then:
		1 * objectMapperMock.readValue(_ as InputStream, TradingCardSetSnapshot[]) >> ([] as TradingCardSetSnapshot[])
		1 * objectMapperMock.readValue(_ as InputStream, TradingCardDeckSnapshot[]) >> ([new TradingCardDeckSnapshot(uid: DECK_UID,
				tradingCardSetUid: SET_UID)] as TradingCardDeckSnapshot[])
		1 * objectMapperMock.readValue(_ as InputStream, TradingCardSnapshot[]) >> ([] as TradingCardSnapshot[])
		0 * _
		StapiRuntimeException stapiRuntimeException = thrown(StapiRuntimeException)
		stapiRuntimeException.message == "Trading card deck ${DECK_UID} references unknown trading card set ${SET_UID}"
	}

	void "throws exception when card references unknown deck"() {
		given:
		objectMapperMock = Mock()
		TradingCardSnapshotProvider tradingCardSnapshotProvider = new TradingCardSnapshotProvider(objectMapperMock)

		when:
		tradingCardSnapshotProvider.tradingCardSets

		then:
		1 * objectMapperMock.readValue(_ as InputStream, TradingCardSetSnapshot[]) >> ([] as TradingCardSetSnapshot[])
		1 * objectMapperMock.readValue(_ as InputStream, TradingCardDeckSnapshot[]) >> ([] as TradingCardDeckSnapshot[])
		1 * objectMapperMock.readValue(_ as InputStream, TradingCardSnapshot[]) >> ([new TradingCardSnapshot(uid: 'TC1',
				tradingCardDeckUid: DECK_UID)] as TradingCardSnapshot[])
		0 * _
		StapiRuntimeException stapiRuntimeException = thrown(StapiRuntimeException)
		stapiRuntimeException.message == "Trading card TC1 references unknown trading card deck ${DECK_UID}"
	}

}
