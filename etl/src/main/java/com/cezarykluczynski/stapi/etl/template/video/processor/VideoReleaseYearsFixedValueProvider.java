package com.cezarykluczynski.stapi.etl.template.video.processor;

import com.cezarykluczynski.stapi.etl.common.dto.FixedValueHolder;
import com.cezarykluczynski.stapi.etl.common.interfaces.FixedValueProvider;
import com.cezarykluczynski.stapi.etl.template.common.dto.datetime.YearRange;
import com.google.common.collect.Maps;
import org.springframework.stereotype.Service;

import java.util.Map;

/**
 * Years of stories of releases, for which Memory Alpha now gives years of releases instead.
 */
@Service
public class VideoReleaseYearsFixedValueProvider implements FixedValueProvider<String, YearRange> {

	private static final Map<String, YearRange> TITLES_TO_YEARS = Maps.newHashMap();

	static {
		TITLES_TO_YEARS.put("DS9 Season 1 DVD", YearRange.of(2369, 2369));
		TITLES_TO_YEARS.put("DS9 Season 2 DVD", YearRange.of(2370, 2370));
		TITLES_TO_YEARS.put("DS9 Season 3 DVD", YearRange.of(2371, 2371));
		TITLES_TO_YEARS.put("DS9 Season 4 DVD", YearRange.of(2372, 2372));
		TITLES_TO_YEARS.put("DS9 Season 5 DVD", YearRange.of(2373, 2373));
		TITLES_TO_YEARS.put("DS9 Season 6 DVD", YearRange.of(2374, 2374));
		TITLES_TO_YEARS.put("DS9 Season 7 DVD", YearRange.of(2375, 2375));
		TITLES_TO_YEARS.put("ENT Season 1 Blu-ray", YearRange.of(2151, 2152));
		TITLES_TO_YEARS.put("ENT Season 1 DVD", YearRange.of(2151, 2152));
		TITLES_TO_YEARS.put("ENT Season 2 Blu-ray", YearRange.of(2152, 2153));
		TITLES_TO_YEARS.put("ENT Season 2 DVD", YearRange.of(2152, 2153));
		TITLES_TO_YEARS.put("ENT Season 3 Blu-ray", YearRange.of(2153, 2154));
		TITLES_TO_YEARS.put("ENT Season 3 DVD", YearRange.of(2153, 2154));
		TITLES_TO_YEARS.put("ENT Season 4 Blu-ray", YearRange.of(2154, 2155));
		TITLES_TO_YEARS.put("ENT Season 4 DVD", YearRange.of(1944, 2370));
		TITLES_TO_YEARS.put("Star Trek (4K Ultra HD)", YearRange.of(2233, 2258));
		TITLES_TO_YEARS.put("Star Trek (DVD)", YearRange.of(2233, 2258));
		TITLES_TO_YEARS.put("Star Trek (Single disc Blu-ray)", YearRange.of(2233, 2258));
		TITLES_TO_YEARS.put("Star Trek (Special Edition)", YearRange.of(2233, 2258));
		TITLES_TO_YEARS.put("Star Trek (Three disc Blu-ray)", YearRange.of(2233, 2258));
		TITLES_TO_YEARS.put("Star Trek Beyond (4K Ultra HD)", YearRange.of(2263, 2263));
		TITLES_TO_YEARS.put("Star Trek Beyond (Blu-ray 3D)", YearRange.of(2263, 2263));
		TITLES_TO_YEARS.put("Star Trek Beyond (Blu-ray)", YearRange.of(2263, 2263));
		TITLES_TO_YEARS.put("Star Trek Beyond (DVD)", YearRange.of(2263, 2263));
		TITLES_TO_YEARS.put("Star Trek Double Feature", YearRange.of(2233, 2259));
		TITLES_TO_YEARS.put("Star Trek II: The Wrath of Khan (2009 DVD)", YearRange.of(2285, 2285));
		TITLES_TO_YEARS.put("Star Trek II: The Wrath of Khan (Blu-ray)", YearRange.of(2285, 2285));
		TITLES_TO_YEARS.put("Star Trek II: The Wrath of Khan (Director's Cut)", YearRange.of(2285, 2285));
		TITLES_TO_YEARS.put("Star Trek II: The Wrath of Khan (The Director's Edition)", YearRange.of(2285, 2285));
		TITLES_TO_YEARS.put("Star Trek II: The Wrath of Khan (digital)", YearRange.of(2285, 2285));
		TITLES_TO_YEARS.put("Star Trek IV: The Voyage Home (VCD)", YearRange.of(1986, 2286));
		TITLES_TO_YEARS.put("Star Trek Into Darkness (4K Ultra HD)", YearRange.of(2259, 2259));
		TITLES_TO_YEARS.put("Star Trek Into Darkness (Blu-ray 3D)", YearRange.of(2259, 2259));
		TITLES_TO_YEARS.put("Star Trek Into Darkness (Blu-ray)", YearRange.of(2259, 2259));
		TITLES_TO_YEARS.put("Star Trek Into Darkness (DVD)", YearRange.of(2259, 2259));
		TITLES_TO_YEARS.put("Star Trek Into Darkness (VCD)", YearRange.of(2259, 2259));
		TITLES_TO_YEARS.put("Star Trek/Star Trek Into Darkness (Blu-ray)", YearRange.of(2233, 2259));
		TITLES_TO_YEARS.put("Star Trek/Star Trek Into Darkness (DVD)", YearRange.of(2233, 2259));
		TITLES_TO_YEARS.put("Star Trek: Deep Space Nine - Movie", YearRange.of(2369, 2375));
		TITLES_TO_YEARS.put("Star Trek: Deep Space Nine - The Complete Series", YearRange.of(2369, 2375));
		TITLES_TO_YEARS.put("Star Trek: Enterprise - The Complete Series (Blu-ray)", YearRange.of(2151, 2155));
		TITLES_TO_YEARS.put("Star Trek: Enterprise - The Complete Series (DVD)", YearRange.of(2121, 2370));
		TITLES_TO_YEARS.put("Star Trek: First Contact (VCD)", YearRange.of(2063, 2373));
		TITLES_TO_YEARS.put("Star Trek: Original Motion Picture Collection (Blu-ray)", YearRange.of(2293, 2293));
		TITLES_TO_YEARS.put("Star Trek: Original Motion Picture Collection (DVD)", YearRange.of(2293, 2293));
		TITLES_TO_YEARS.put("Star Trek: The Next Generation - The Complete Series (Blu-ray)", YearRange.of(2364, 2370));
		TITLES_TO_YEARS.put("Star Trek: The Next Generation Motion Picture Collection (Blu-ray)", YearRange.of(2063, 2379));
		TITLES_TO_YEARS.put("Star Trek: The Next Generation Motion Picture Collection (DVD)", YearRange.of(2063, 2379));
		TITLES_TO_YEARS.put("Star Trek: The Original Series - The Roddenberry Vault", YearRange.of(2254, 2269));
		TITLES_TO_YEARS.put("Star Trek: Voyager - The Complete Collection", YearRange.of(2371, 2378));
		TITLES_TO_YEARS.put("The Best of Star Trek: The Next Generation, Volumes 1 & 2", YearRange.of(2365, 2369));
		TITLES_TO_YEARS.put("VOY Season 1 DVD", YearRange.of(2371, 2371));
		TITLES_TO_YEARS.put("VOY Season 2 DVD", YearRange.of(2371, 2372));
		TITLES_TO_YEARS.put("VOY Season 3 DVD", YearRange.of(2373, 2373));
		TITLES_TO_YEARS.put("VOY Season 5 DVD", YearRange.of(2375, 2375));
		TITLES_TO_YEARS.put("VOY Season 6 DVD", YearRange.of(2376, 2376));
		TITLES_TO_YEARS.put("VOY Season 7 DVD", YearRange.of(2377, 2404));
	}

	@Override
	public FixedValueHolder<YearRange> getSearchedValue(String key) {
		return FixedValueHolder.of(TITLES_TO_YEARS.containsKey(key), TITLES_TO_YEARS.get(key));
	}

}
