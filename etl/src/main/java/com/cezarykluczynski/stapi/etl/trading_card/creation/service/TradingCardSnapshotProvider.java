package com.cezarykluczynski.stapi.etl.trading_card.creation.service;

import com.cezarykluczynski.stapi.etl.trading_card.creation.dto.TradingCardDeckSnapshot;
import com.cezarykluczynski.stapi.etl.trading_card.creation.dto.TradingCardSetSnapshot;
import com.cezarykluczynski.stapi.etl.trading_card.creation.dto.TradingCardSnapshot;
import com.cezarykluczynski.stapi.util.exception.StapiRuntimeException;
import com.google.common.collect.Lists;
import com.google.common.collect.Maps;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Provides frozen trading card data. The original source, startrekcards.com, is no longer available, so the data
 * is loaded from a snapshot of the 2023-05 STAPI release, stored on the classpath.
 */
@Service
@Slf4j
public class TradingCardSnapshotProvider {

	static final String TRADING_CARD_SETS_PATH = "trading_card/trading_card_sets.json";
	static final String TRADING_CARD_DECKS_PATH = "trading_card/trading_card_decks.json";
	static final String TRADING_CARDS_PATH = "trading_card/trading_cards.json";

	private final ObjectMapper objectMapper;

	private List<TradingCardSetSnapshot> tradingCardSets;

	private Map<String, List<TradingCardDeckSnapshot>> tradingCardDecksBySetUid;

	private Map<String, List<TradingCardSnapshot>> tradingCardsByDeckUid;

	@SuppressFBWarnings("EI_EXPOSE_REP2")
	public TradingCardSnapshotProvider(ObjectMapper objectMapper) {
		this.objectMapper = objectMapper;
	}

	public synchronized List<TradingCardSetSnapshot> getTradingCardSets() {
		load();
		return Lists.newArrayList(tradingCardSets);
	}

	public synchronized List<TradingCardDeckSnapshot> getTradingCardDecks(String tradingCardSetUid) {
		load();
		return Lists.newArrayList(tradingCardDecksBySetUid.getOrDefault(tradingCardSetUid, Lists.newArrayList()));
	}

	public synchronized List<TradingCardSnapshot> getTradingCards(String tradingCardDeckUid) {
		load();
		return Lists.newArrayList(tradingCardsByDeckUid.getOrDefault(tradingCardDeckUid, Lists.newArrayList()));
	}

	private void load() {
		if (tradingCardSets != null) {
			return;
		}

		List<TradingCardSetSnapshot> sets = Lists.newArrayList(read(TRADING_CARD_SETS_PATH, TradingCardSetSnapshot[].class));
		List<TradingCardDeckSnapshot> decks = Lists.newArrayList(read(TRADING_CARD_DECKS_PATH, TradingCardDeckSnapshot[].class));
		List<TradingCardSnapshot> cards = Lists.newArrayList(read(TRADING_CARDS_PATH, TradingCardSnapshot[].class));

		Set<String> setUids = sets.stream().map(TradingCardSetSnapshot::getUid).collect(Collectors.toSet());
		Set<String> deckUids = decks.stream().map(TradingCardDeckSnapshot::getUid).collect(Collectors.toSet());
		decks.stream()
				.filter(deck -> !setUids.contains(deck.getTradingCardSetUid()))
				.findFirst()
				.ifPresent(deck -> {
					throw new StapiRuntimeException(String.format("Trading card deck %s references unknown trading card set %s",
							deck.getUid(), deck.getTradingCardSetUid()));
				});
		cards.stream()
				.filter(card -> !deckUids.contains(card.getTradingCardDeckUid()))
				.findFirst()
				.ifPresent(card -> {
					throw new StapiRuntimeException(String.format("Trading card %s references unknown trading card deck %s",
							card.getUid(), card.getTradingCardDeckUid()));
				});

		Map<String, List<TradingCardDeckSnapshot>> decksBySetUid = Maps.newHashMap();
		decks.forEach(deck -> decksBySetUid.computeIfAbsent(deck.getTradingCardSetUid(), key -> Lists.newArrayList()).add(deck));
		Map<String, List<TradingCardSnapshot>> cardsByDeckUid = Maps.newHashMap();
		cards.forEach(card -> cardsByDeckUid.computeIfAbsent(card.getTradingCardDeckUid(), key -> Lists.newArrayList()).add(card));

		tradingCardDecksBySetUid = decksBySetUid;
		tradingCardsByDeckUid = cardsByDeckUid;
		tradingCardSets = sets;
		log.info("Loaded trading card snapshot: {} sets, {} decks, {} cards", sets.size(), decks.size(), cards.size());
	}

	private <T> T[] read(String path, Class<T[]> type) {
		try (InputStream inputStream = new ClassPathResource(path).getInputStream()) {
			return objectMapper.readValue(inputStream, type);
		} catch (IOException e) {
			throw new StapiRuntimeException(String.format("Could not read trading card snapshot %s", path), e);
		}
	}

}
