package com.cezarykluczynski.stapi.etl.common.service.step.fix.repeat

import spock.lang.Specification

class RepeatLogReaderTest extends Specification {

	void "counts warnings and errors like in a running application"() {
		expect:
		new RepeatLogReader().countPatterns([
				'2026-12-26 12:00:00.123  INFO 55 c.c.s.e.A                                  :: Page "X" read ',
				'2026-12-26 12:00:00.123  WARN 55 c.c.s.e.template.Parser                    :: Page "X" has 5 dates ',
				'2026-12-26 12:00:01.123  WARN 55 c.c.s.e.template.Parser                    :: Page "Y" has 12 dates ',
				'2026-12-26 12:00:02.123 ERROR 55 c.c.s.e.Reader                             :: Failed ',
				'java.lang.IllegalStateException: No "Z"',
				'\tat com.example.A.b(A.java:5)',
				'2026-12-26 12:00:02.123 ERROR 55 c.c.s.e.Reader                             :: Last ',
		]) == ['WARN Parser: Page # has # dates': 2, 'ERROR Reader: Failed (java.lang.IllegalStateException: No #)': 1, 'ERROR Reader: Last': 1]
	}

}
