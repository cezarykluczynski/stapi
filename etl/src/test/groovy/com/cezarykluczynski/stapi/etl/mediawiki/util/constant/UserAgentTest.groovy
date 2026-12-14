package com.cezarykluczynski.stapi.etl.mediawiki.util.constant

import spock.lang.Specification

class UserAgentTest extends Specification {

	void "names STAPI and links stapi.co, with 'dev' as version when not running from the jar"() {
		expect:
		UserAgent.VALUE == 'STAPI-ETL/dev (https://stapi.co)'
	}

}
