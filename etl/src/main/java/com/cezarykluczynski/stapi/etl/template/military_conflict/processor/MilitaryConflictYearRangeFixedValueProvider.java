package com.cezarykluczynski.stapi.etl.template.military_conflict.processor;

import com.cezarykluczynski.stapi.etl.common.dto.FixedValueHolder;
import com.cezarykluczynski.stapi.etl.common.interfaces.FixedValueProvider;
import com.cezarykluczynski.stapi.etl.template.common.dto.datetime.YearRange;
import com.google.common.collect.Maps;
import org.springframework.stereotype.Service;

import java.util.Map;

@Service
public class MilitaryConflictYearRangeFixedValueProvider implements FixedValueProvider<String, YearRange> {

	private static final Map<String, YearRange> TITLES_TO_YEAR_RANGES = Maps.newHashMap();

	static {
		TITLES_TO_YEAR_RANGES.put("Attack on Mars", YearRange.of(2385, 2385));
		TITLES_TO_YEAR_RANGES.put("Augment Crisis", YearRange.of(2154, 2154));
		TITLES_TO_YEAR_RANGES.put("Babel Crisis", YearRange.of(2154, 2154));
		TITLES_TO_YEAR_RANGES.put("Battle of Earth", YearRange.of(2258, 2258));
		TITLES_TO_YEAR_RANGES.put("Battle of Frontier Day", YearRange.of(2401, 2401));
		TITLES_TO_YEAR_RANGES.put("Battle of Sector 001", YearRange.of(2373, 2373));
		TITLES_TO_YEAR_RANGES.put("Battle of Trafalgar", YearRange.of(1805, 1805));
		TITLES_TO_YEAR_RANGES.put("Battle of Wolf 359", YearRange.of(2367, 2367));
		TITLES_TO_YEAR_RANGES.put("Battle of the Akaali Homeworld", YearRange.of(2151, 2151));
		TITLES_TO_YEAR_RANGES.put("Battle of the Binary Stars", YearRange.of(2256, 2256));
		TITLES_TO_YEAR_RANGES.put("Battle of the doughnuts", YearRange.of(1953, 1953));
		TITLES_TO_YEAR_RANGES.put("Bell Riots", YearRange.of(2024, 2024));
		TITLES_TO_YEAR_RANGES.put("Destruction of Vulcan", YearRange.of(2258, 2258));
		TITLES_TO_YEAR_RANGES.put("Federation-Klingon War (alternate timeline)", YearRange.of(2346, 2366));
		TITLES_TO_YEAR_RANGES.put("Federation-Vau N'Akat conflict", YearRange.of(2383, 2385));
		TITLES_TO_YEAR_RANGES.put("World War III", YearRange.of(2026, 2053));
	}

	@Override
	public FixedValueHolder<YearRange> getSearchedValue(String key) {
		return FixedValueHolder.of(TITLES_TO_YEAR_RANGES.containsKey(key), TITLES_TO_YEAR_RANGES.get(key));
	}

}
