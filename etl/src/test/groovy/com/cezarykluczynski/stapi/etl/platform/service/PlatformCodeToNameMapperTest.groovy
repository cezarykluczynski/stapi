package com.cezarykluczynski.stapi.etl.platform.service

import spock.lang.Specification

class PlatformCodeToNameMapperTest extends Specification {

	private PlatformCodeToNameMapper platformCodeToNameMapper

	void setup() {
		platformCodeToNameMapper = new PlatformCodeToNameMapper()
	}

	void "provides name for known code"() {
		expect:
		platformCodeToNameMapper.map('gamegear') == 'Sega Game Gear'
		platformCodeToNameMapper.map('meta') == 'Meta Quest'
		platformCodeToNameMapper.map('switch2') == 'Nintendo Switch 2'
		platformCodeToNameMapper.map('vr') == 'Virtual reality'
	}

	void "provides null for unknown code"() {
		expect:
		platformCodeToNameMapper.map('mainframe') == null
	}

}
