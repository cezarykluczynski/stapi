package com.cezarykluczynski.stapi.etl.template.common.factory;

import com.cezarykluczynski.stapi.etl.common.dto.FixedValueHolder;
import com.cezarykluczynski.stapi.etl.common.interfaces.FixedValueProvider;
import com.google.common.collect.Maps;
import org.springframework.stereotype.Service;

import java.util.Map;

@Service
public class ExternalLinkResourceIdFixedValueProvider implements FixedValueProvider<String, String> {

	private static final Map<String, String> RESOURCE_ID_MAP = Maps.newHashMap();

	static {
		// Dan Jolley
		RESOURCE_ID_MAP.put("nm 6568673", "nm6568673");
		// Mario West
		RESOURCE_ID_MAP.put("scoutdonavan Scout Donavan", "scoutdonavan");
	}

	@Override
	public FixedValueHolder<String> getSearchedValue(String key) {
		return FixedValueHolder.of(RESOURCE_ID_MAP.containsKey(key), RESOURCE_ID_MAP.get(key));
	}

}
