package com.cezarykluczynski.stapi.etl.genderize.client;

import com.cezarykluczynski.stapi.etl.genderize.dto.NameGenderDTO;

public interface GenderizeClient {

	/**
	 * Answers less certain than this are not used.
	 */
	float MINIMAL_PROBABILITY = 0.95f;

	NameGenderDTO getNameGender(String name);

}
