package com.cezarykluczynski.stapi.etl.company.creation.provider;

import java.util.List;

/**
 * Streaming services that Memory Alpha does not put into any company category (they are only in Category:Digital
 * releases or Category:Web content), but that other entities link to as companies, e.g. as a series' network.
 * Category:Digital releases is not read as a whole, because most of its pages are digital releases, not companies.
 * When Memory Alpha puts one of these pages into a company category, it is found through the category and not added twice.
 */
public final class UncategorizedStreamingServices {

	public static final List<String> TITLES = List.of("Fandango at Home", "Google Play", "Movies Anywhere", "YouTube");

	private UncategorizedStreamingServices() {
	}

	public static boolean contains(String title) {
		return title != null && TITLES.contains(title);
	}

}
