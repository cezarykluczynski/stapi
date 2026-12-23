package com.cezarykluczynski.stapi.etl.template.book.processor;

import com.cezarykluczynski.stapi.etl.common.dto.FixedValueHolder;
import com.cezarykluczynski.stapi.etl.common.interfaces.FixedValueProvider;
import com.cezarykluczynski.stapi.etl.template.common.dto.datetime.YearRange;
import com.google.common.collect.Maps;
import org.springframework.stereotype.Service;

import java.util.Map;

@Service
public class BookYearsFixedValueProvider implements FixedValueProvider<String, YearRange> {

	private static final Map<String, YearRange> TITLES_TO_YEARS = Maps.newHashMap();

	static {
		TITLES_TO_YEARS.put("Patterns of Interference", YearRange.of(2165, 2166));
	}

	@Override
	public FixedValueHolder<YearRange> getSearchedValue(String key) {
		return FixedValueHolder.of(TITLES_TO_YEARS.containsKey(key), TITLES_TO_YEARS.get(key));
	}

}
