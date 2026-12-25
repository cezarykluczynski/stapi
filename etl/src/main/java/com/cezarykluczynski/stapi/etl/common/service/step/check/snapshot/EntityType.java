package com.cezarykluczynski.stapi.etl.common.service.step.check.snapshot;

import com.cezarykluczynski.stapi.etl.util.constant.StepName;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.util.Arrays;
import java.util.Optional;

/**
 * Entities that the REST API serves, in the order in which the ETL creates them, with the newest version of their endpoints.
 */
@Getter
@RequiredArgsConstructor
public enum EntityType {

	COMPANY("company", 2, 2, "CO", StepName.CREATE_COMPANIES),
	SERIES("series", 1, 1, "SE", StepName.CREATE_SERIES),
	SEASON("season", 1, 1, "SA", StepName.CREATE_SEASONS),
	PERFORMER("performer", 2, 2, "PE", StepName.CREATE_PERFORMERS),
	STAFF("staff", 2, 2, "ST", StepName.CREATE_STAFF),
	ASTRONOMICAL_OBJECT("astronomicalObject", 2, 2, "AS", StepName.CREATE_ASTRONOMICAL_OBJECTS),
	SPECIES("species", 2, 2, "SP", StepName.CREATE_SPECIES),
	ORGANIZATION("organization", 1, 1, "OR", StepName.CREATE_ORGANIZATIONS),
	TITLE("title", 2, 2, "TI", StepName.CREATE_TITLES),
	OCCUPATION("occupation", 2, 2, "OC", StepName.CREATE_OCCUPATIONS),
	CHARACTER("character", 1, 1, "CH", StepName.CREATE_CHARACTERS),
	EPISODE("episode", 1, 1, "EP", StepName.CREATE_EPISODES),
	MOVIE("movie", 1, 1, "MO", StepName.CREATE_MOVIES),
	COMIC_SERIES("comicSeries", 1, 1, "CS", StepName.CREATE_COMIC_SERIES),
	COMICS("comics", 1, 1, "CC", StepName.CREATE_COMICS),
	COMIC_STRIP("comicStrip", 1, 1, "CT", StepName.CREATE_COMIC_STRIPS),
	COMIC_COLLECTION("comicCollection", 1, 2, "CL", StepName.CREATE_COMIC_COLLECTIONS),
	FOOD("food", 1, 1, "FO", StepName.CREATE_FOODS),
	LOCATION("location", 2, 2, "LO", StepName.CREATE_LOCATIONS),
	BOOK_SERIES("bookSeries", 1, 1, "BS", StepName.CREATE_BOOK_SERIES),
	BOOK("book", 2, 2, "BO", StepName.CREATE_BOOKS),
	BOOK_COLLECTION("bookCollection", 1, 1, "BC", StepName.CREATE_BOOK_COLLECTIONS),
	MAGAZINE_SERIES("magazineSeries", 1, 1, "MS", StepName.CREATE_MAGAZINE_SERIES),
	MAGAZINE("magazine", 1, 1, "MA", StepName.CREATE_MAGAZINES),
	LITERATURE("literature", 1, 1, "LI", StepName.CREATE_LITERATURE),
	VIDEO_RELEASE("videoRelease", 2, 2, "VI", StepName.CREATE_VIDEO_RELEASES),
	TRADING_CARD_SET("tradingCardSet", 1, 1, "TCS", StepName.CREATE_TRADING_CARDS),
	TRADING_CARD_DECK("tradingCardDeck", 1, 1, "TCD", StepName.CREATE_TRADING_CARDS),
	TRADING_CARD("tradingCard", 1, 1, "TC", StepName.CREATE_TRADING_CARDS),
	VIDEO_GAME("videoGame", 1, 1, "VG", StepName.CREATE_VIDEO_GAMES),
	SOUNDTRACK("soundtrack", 1, 1, "SO", StepName.CREATE_SOUNDTRACKS),
	WEAPON("weapon", 2, 2, "WE", StepName.CREATE_WEAPONS),
	TECHNOLOGY("technology", 2, 2, "TE", StepName.CREATE_TECHNOLOGY),
	SPACECRAFT_CLASS("spacecraftClass", 2, 3, "SC", StepName.CREATE_SPACECRAFT_CLASSES),
	SPACECRAFT("spacecraft", 2, 2, "SR", StepName.CREATE_SPACECRAFTS),
	MATERIAL("material", 1, 1, "MT", StepName.CREATE_MATERIALS),
	CONFLICT("conflict", 1, 2, "CF", StepName.CREATE_CONFLICTS),
	ANIMAL("animal", 1, 1, "AN", StepName.CREATE_ANIMALS),
	ELEMENT("element", 2, 2, "EL", StepName.CREATE_ELEMENTS),
	MEDICAL_CONDITION("medicalCondition", 1, 1, "ME", StepName.CREATE_MEDICAL_CONDITIONS);

	private final String apiName;
	private final int searchVersion;
	private final int fullVersion;
	private final String uidPrefix;
	private final String createdByStep;

	public static Optional<EntityType> ofUid(String uid) {
		// sets and decks come before cards, whose prefix is the beginning of theirs
		return Arrays.stream(values())
				.filter(entityType -> uid.startsWith(entityType.uidPrefix))
				.findFirst();
	}

}
