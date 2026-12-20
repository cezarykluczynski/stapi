package com.cezarykluczynski.stapi.etl.genderize.client;

import com.cezarykluczynski.stapi.etl.genderize.dto.NameGenderDTO;

public interface GenderizeClient {

	/**
	 * Answers less certain than this are not used.
	 */
	float MINIMAL_PROBABILITY = 0.95f;

	/**
	 * Answers less certain than this are not expected to ever become certain enough, so the name is not asked for again.
	 */
	float HOPELESS_PROBABILITY = 0.9f;

	NameGenderDTO getNameGender(String name);

}
