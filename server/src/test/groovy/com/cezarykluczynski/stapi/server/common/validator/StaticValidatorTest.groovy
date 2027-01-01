package com.cezarykluczynski.stapi.server.common.validator

import com.cezarykluczynski.stapi.server.common.validator.exceptions.MissingUIDException
import com.cezarykluczynski.stapi.server.common.validator.exceptions.UidNotFoundException
import spock.lang.Specification

class StaticValidatorTest extends Specification {

	void "throws exception when UID is missing"() {
		when:
		StaticValidator.requireUid(uid)

		then:
		thrown(MissingUIDException)

		where:
		uid << [null, '', ' ']
	}

	void "does not throw exception when UID is not null"() {
		when:
		StaticValidator.requireUid('not null')

		then:
		notThrown(MissingUIDException)
	}

	void "returns the only entity"() {
		expect:
		StaticValidator.requireFound(['entity']) == 'entity'
	}

	void "throws exception when there is no entity"() {
		when:
		StaticValidator.requireFound([])

		then:
		thrown(UidNotFoundException)
	}

}
