package com.cezarykluczynski.stapi.etl.common.service.step.fix.proof

import com.cezarykluczynski.stapi.etl.common.service.step.check.compare.Difference
import com.cezarykluczynski.stapi.etl.common.service.step.check.compare.DifferenceKind
import com.cezarykluczynski.stapi.etl.common.service.step.check.snapshot.EntityType
import spock.lang.Specification

class DifferenceFormatterTest extends Specification {

	void "describes differences"() {
		expect:
		DifferenceFormatter.format(new Difference(EntityType.MAGAZINE, 'A', 'Trek', field, kind, oldValue, null, null)) == text

		where:
		field    | kind                          | oldValue  | text
		null     | DifferenceKind.RECORD_REMOVED | null      | 'MAGAZINE RECORD_REMOVED: Trek'
		'issues' | DifferenceKind.VALUE_LOST     | '5'       | 'MAGAZINE VALUE_LOST: Trek, issues: 5 -> empty'
		'issues' | DifferenceKind.VALUE_LOST     | 'a' * 300 | 'MAGAZINE VALUE_LOST: Trek, issues: ' + 'a' * 197 + '... -> empty'
	}

}
