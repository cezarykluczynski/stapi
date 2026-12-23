package com.cezarykluczynski.stapi.etl.template.video_game.processor;

import com.cezarykluczynski.stapi.etl.common.dto.FixedValueHolder;
import com.cezarykluczynski.stapi.etl.common.interfaces.FixedValueProvider;
import com.cezarykluczynski.stapi.etl.template.common.dto.datetime.StardateYearDTO;
import com.google.common.collect.Maps;
import org.springframework.stereotype.Service;

import java.util.Map;

@Service
public class VideoGameStardateYearFixedValueProvider implements FixedValueProvider<String, StardateYearDTO> {

	private static final Map<String, StardateYearDTO> TITLES_TO_STARDATES_AND_YEARS = Maps.newHashMap();

	static {
		TITLES_TO_STARDATES_AND_YEARS.put("Star Trek: Armada", StardateYearDTO.of(41153.7F, 53563.2F, 2364, 2376));
		TITLES_TO_STARDATES_AND_YEARS.put("Star Trek: Elite Force II", StardateYearDTO.of(54973.4F, 57080.1F, 2378, 2380));
	}

	@Override
	public FixedValueHolder<StardateYearDTO> getSearchedValue(String key) {
		return FixedValueHolder.of(TITLES_TO_STARDATES_AND_YEARS.containsKey(key), TITLES_TO_STARDATES_AND_YEARS.get(key));
	}

}
