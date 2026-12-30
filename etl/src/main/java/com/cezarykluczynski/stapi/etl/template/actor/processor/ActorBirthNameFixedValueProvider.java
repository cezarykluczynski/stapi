package com.cezarykluczynski.stapi.etl.template.actor.processor;

import com.cezarykluczynski.stapi.etl.common.dto.FixedValueHolder;
import com.cezarykluczynski.stapi.etl.common.interfaces.FixedValueProvider;
import com.google.common.collect.Maps;
import org.springframework.stereotype.Service;

import java.util.Map;

@Service
public class ActorBirthNameFixedValueProvider implements FixedValueProvider<String, String> {

	private static final Map<String, String> TITLE_TO_BIRTH_NAME_MAP = Maps.newHashMap();

	static {
		TITLE_TO_BIRTH_NAME_MAP.put("Joyce McNeal", "Joyce Louise McNeal");
	}

	@Override
	public FixedValueHolder<String> getSearchedValue(String key) {
		return FixedValueHolder.of(TITLE_TO_BIRTH_NAME_MAP.containsKey(key), TITLE_TO_BIRTH_NAME_MAP.get(key));
	}

}
