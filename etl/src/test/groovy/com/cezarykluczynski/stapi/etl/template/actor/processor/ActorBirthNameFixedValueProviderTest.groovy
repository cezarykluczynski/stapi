package com.cezarykluczynski.stapi.etl.template.actor.processor

import spock.lang.Specification

class ActorBirthNameFixedValueProviderTest extends Specification {

	private ActorBirthNameFixedValueProvider actorBirthNameFixedValueProvider

	void setup() {
		actorBirthNameFixedValueProvider = new ActorBirthNameFixedValueProvider()
	}

	void "provides fixed birth name"() {
		expect:
		actorBirthNameFixedValueProvider.getSearchedValue('Joyce McNeal').found
		actorBirthNameFixedValueProvider.getSearchedValue('Joyce McNeal').value == 'Joyce Louise McNeal'
	}

	void "tells when there is no fixed birth name"() {
		expect:
		!actorBirthNameFixedValueProvider.getSearchedValue('Jonathan Frakes').found
		actorBirthNameFixedValueProvider.getSearchedValue('Jonathan Frakes').value == null
	}

}
