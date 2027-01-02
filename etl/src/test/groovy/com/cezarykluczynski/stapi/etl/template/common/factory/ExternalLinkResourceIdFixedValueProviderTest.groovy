package com.cezarykluczynski.stapi.etl.template.common.factory

import spock.lang.Specification

class ExternalLinkResourceIdFixedValueProviderTest extends Specification {

	private ExternalLinkResourceIdFixedValueProvider externalLinkResourceIdFixedValueProvider

	void setup() {
		externalLinkResourceIdFixedValueProvider = new ExternalLinkResourceIdFixedValueProvider()
	}

	void "provides fixed resource id"() {
		expect:
		externalLinkResourceIdFixedValueProvider.getSearchedValue('nm 6568673').found
		externalLinkResourceIdFixedValueProvider.getSearchedValue('nm 6568673').value == 'nm6568673'
		externalLinkResourceIdFixedValueProvider.getSearchedValue('scoutdonavan Scout Donavan').found
		externalLinkResourceIdFixedValueProvider.getSearchedValue('scoutdonavan Scout Donavan').value == 'scoutdonavan'
		externalLinkResourceIdFixedValueProvider.getSearchedValue('/brentspiner.html').value == 'brentspiner.html'
		externalLinkResourceIdFixedValueProvider.getSearchedValue('#!/KaironJohn').value == 'KaironJohn'
		externalLinkResourceIdFixedValueProvider.getSearchedValue('/resources/scripts/168.txt').value == 'resources/scripts/168.txt'
	}

	void "tells when there is no fixed resource id"() {
		expect:
		!externalLinkResourceIdFixedValueProvider.getSearchedValue('nm0000638').found
		externalLinkResourceIdFixedValueProvider.getSearchedValue('nm0000638').value == null
	}

}
