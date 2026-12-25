package com.cezarykluczynski.stapi.etl.common.service.step.check.tool

import spock.lang.Specification

class WikiRequestBudgetTest extends Specification {

	void "allows as many requests as the limit"() {
		given:
		WikiRequestBudget wikiRequestBudget = new WikiRequestBudget(2)

		when:
		2.times { wikiRequestBudget.use() }

		then:
		notThrown(IllegalArgumentException)

		when:
		wikiRequestBudget.use()

		then:
		thrown(IllegalArgumentException)
	}

}
