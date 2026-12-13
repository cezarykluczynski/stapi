package com.cezarykluczynski.stapi.etl.trading_card.creation.processor;

import com.cezarykluczynski.stapi.etl.country.dto.CountryDTO;
import com.cezarykluczynski.stapi.etl.country.service.CountryFactory;
import com.cezarykluczynski.stapi.etl.trading_card.creation.dto.TradingCardDeckSnapshot;
import com.cezarykluczynski.stapi.etl.trading_card.creation.dto.TradingCardSetSnapshot;
import com.cezarykluczynski.stapi.etl.trading_card.creation.dto.TradingCardSnapshot;
import com.cezarykluczynski.stapi.etl.trading_card.creation.service.TradingCardSnapshotProvider;
import com.cezarykluczynski.stapi.model.company.repository.CompanyRepository;
import com.cezarykluczynski.stapi.model.trading_card.entity.TradingCard;
import com.cezarykluczynski.stapi.model.trading_card_deck.entity.TradingCardDeck;
import com.cezarykluczynski.stapi.model.trading_card_set.entity.TradingCardSet;
import lombok.extern.slf4j.Slf4j;
import org.springframework.batch.infrastructure.item.ItemProcessor;
import org.springframework.stereotype.Service;

@Service
@Slf4j
public class TradingCardSetProcessor implements ItemProcessor<TradingCardSetSnapshot, TradingCardSet> {

	private final TradingCardSnapshotProvider tradingCardSnapshotProvider;

	private final CompanyRepository companyRepository;

	private final CountryFactory countryFactory;

	public TradingCardSetProcessor(TradingCardSnapshotProvider tradingCardSnapshotProvider, CompanyRepository companyRepository,
			CountryFactory countryFactory) {
		this.tradingCardSnapshotProvider = tradingCardSnapshotProvider;
		this.companyRepository = companyRepository;
		this.countryFactory = countryFactory;
	}

	@Override
	public TradingCardSet process(TradingCardSetSnapshot item) throws Exception {
		TradingCardSet tradingCardSet = new TradingCardSet();
		tradingCardSet.setUid(item.getUid());
		tradingCardSet.setName(item.getName());
		tradingCardSet.setReleaseYear(item.getReleaseYear());
		tradingCardSet.setReleaseMonth(item.getReleaseMonth());
		tradingCardSet.setReleaseDay(item.getReleaseDay());
		tradingCardSet.setCardsPerPack(item.getCardsPerPack());
		tradingCardSet.setPacksPerBox(item.getPacksPerBox());
		tradingCardSet.setBoxesPerCase(item.getBoxesPerCase());
		tradingCardSet.setProductionRun(item.getProductionRun());
		tradingCardSet.setProductionRunUnit(item.getProductionRunUnit());
		tradingCardSet.setCardWidth(item.getCardWidth());
		tradingCardSet.setCardHeight(item.getCardHeight());

		item.getManufacturers().forEach(manufacturer -> companyRepository.findByUid(manufacturer.getUid())
				.ifPresentOrElse(tradingCardSet.getManufacturers()::add, () -> log.warn(
						"Company {} ({}) not found, so it was not added as a manufacturer of trading card set {}",
						manufacturer.getUid(), manufacturer.getName(), item.getName())));
		item.getCountriesOfOrigin().forEach(country -> tradingCardSet.getCountriesOfOrigin()
				.add(countryFactory.create(CountryDTO.of(country.getName(), country.getCode()))));

		for (TradingCardDeckSnapshot tradingCardDeckSnapshot : tradingCardSnapshotProvider.getTradingCardDecks(item.getUid())) {
			TradingCardDeck tradingCardDeck = toTradingCardDeck(tradingCardDeckSnapshot, tradingCardSet);
			tradingCardSet.getTradingCardDecks().add(tradingCardDeck);
			for (TradingCardSnapshot tradingCardSnapshot : tradingCardSnapshotProvider.getTradingCards(tradingCardDeckSnapshot.getUid())) {
				TradingCard tradingCard = toTradingCard(tradingCardSnapshot, tradingCardSet, tradingCardDeck);
				tradingCardDeck.getTradingCards().add(tradingCard);
				tradingCardSet.getTradingCards().add(tradingCard);
			}
		}

		return tradingCardSet;
	}

	private static TradingCardDeck toTradingCardDeck(TradingCardDeckSnapshot tradingCardDeckSnapshot, TradingCardSet tradingCardSet) {
		TradingCardDeck tradingCardDeck = new TradingCardDeck();
		tradingCardDeck.setUid(tradingCardDeckSnapshot.getUid());
		tradingCardDeck.setName(tradingCardDeckSnapshot.getName());
		tradingCardDeck.setFrequency(tradingCardDeckSnapshot.getFrequency());
		tradingCardDeck.setTradingCardSet(tradingCardSet);
		return tradingCardDeck;
	}

	private static TradingCard toTradingCard(TradingCardSnapshot tradingCardSnapshot, TradingCardSet tradingCardSet,
			TradingCardDeck tradingCardDeck) {
		TradingCard tradingCard = new TradingCard();
		tradingCard.setUid(tradingCardSnapshot.getUid());
		tradingCard.setName(tradingCardSnapshot.getName());
		tradingCard.setNumber(tradingCardSnapshot.getNumber());
		tradingCard.setReleaseYear(tradingCardSnapshot.getReleaseYear());
		tradingCard.setProductionRun(tradingCardSnapshot.getProductionRun());
		tradingCard.setTradingCardSet(tradingCardSet);
		tradingCard.setTradingCardDeck(tradingCardDeck);
		return tradingCard;
	}

}
