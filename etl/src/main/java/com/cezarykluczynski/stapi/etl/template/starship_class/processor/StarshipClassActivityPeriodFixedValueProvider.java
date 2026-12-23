package com.cezarykluczynski.stapi.etl.template.starship_class.processor;

import com.cezarykluczynski.stapi.etl.common.dto.FixedValueHolder;
import com.cezarykluczynski.stapi.etl.common.interfaces.FixedValueProvider;
import com.cezarykluczynski.stapi.etl.template.starship_class.dto.ActivityPeriodDTO;
import com.google.common.collect.Maps;
import org.springframework.stereotype.Service;

import java.util.Map;

@Service
@SuppressWarnings("MultipleStringLiterals")
public class StarshipClassActivityPeriodFixedValueProvider implements FixedValueProvider<String, ActivityPeriodDTO> {

	private static final Map<String, ActivityPeriodDTO> TITLES_TO_ACTIVITY_PERIODS = Maps.newHashMap();

	static {
		TITLES_TO_ACTIVITY_PERIODS.put("D7 class", ActivityPeriodDTO.of("2250s", "2270s"));
		TITLES_TO_ACTIVITY_PERIODS.put("New Orleans class", ActivityPeriodDTO.of("2360s", "2370s"));
		TITLES_TO_ACTIVITY_PERIODS.put("Prometheus class", ActivityPeriodDTO.of("2370s", "2380s"));
		TITLES_TO_ACTIVITY_PERIODS.put("Soyuz class", ActivityPeriodDTO.of("2270s", "2280s"));
	}

	@Override
	public FixedValueHolder<ActivityPeriodDTO> getSearchedValue(String key) {
		return FixedValueHolder.of(TITLES_TO_ACTIVITY_PERIODS.containsKey(key), TITLES_TO_ACTIVITY_PERIODS.get(key));
	}

}
