package com.cezarykluczynski.stapi.etl.template.video_game.processor

import com.cezarykluczynski.stapi.etl.common.dto.FixedValueHolder
import com.cezarykluczynski.stapi.etl.template.common.dto.datetime.StardateYearDTO
import spock.lang.Specification

class VideoGameStardateYearFixedValueProviderTest extends Specification {

	private VideoGameStardateYearFixedValueProvider videoGameStardateYearFixedValueProvider

	void setup() {
		videoGameStardateYearFixedValueProvider = new VideoGameStardateYearFixedValueProvider()
	}

	void "provides stardates and years for known title"() {
		when:
		FixedValueHolder<StardateYearDTO> fixedValueHolder = videoGameStardateYearFixedValueProvider.getSearchedValue('Star Trek: Armada')

		then:
		fixedValueHolder.found
		fixedValueHolder.value == StardateYearDTO.of(41153.7F, 53563.2F, 2364, 2376)
	}

	void "does not provide stardates and years for unknown title"() {
		expect:
		!videoGameStardateYearFixedValueProvider.getSearchedValue('Unknown').found
	}

}
