package com.cezarykluczynski.stapi.etl.client

import com.cezarykluczynski.stapi.etl.genderize.client.GenderizeClientConnectableImpl
import com.cezarykluczynski.stapi.etl.genderize.dto.NameGenderDTO
import com.cezarykluczynski.stapi.etl.genderize.store.RunGenderizeAnswersStore
import com.cezarykluczynski.stapi.etl.genderize.store.S3GenderizeAnswersStore
import org.springframework.beans.factory.ObjectProvider
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.client.HttpClientErrorException
import org.springframework.web.client.ResourceAccessException
import org.springframework.web.client.RestTemplate
import spock.lang.Specification

import java.util.function.Consumer

class GenderizeClientConnectableImplTest extends Specification {

	private static final String NAME = 'John'
	private static final String GENDER = 'male'
	private static final String NAME_PRODUCING_404 = 'Mark'
	private static final String NAME_PRODUCING_NULL_GENDER = 'Tom'
	private static final String URL = 'https://mock.genderize.io/'
	private static final String REQUEST_URL = 'https://mock.genderize.io/?name={name}'
	private static final String API_KEY = 'API_KEY'

	private RestTemplate restTemplateMock

	private ObjectProvider<S3GenderizeAnswersStore> s3GenderizeAnswersStoreProviderMock

	private ObjectProvider<RunGenderizeAnswersStore> runGenderizeAnswersStoreProviderMock

	private GenderizeClientConnectableImpl genderizeClientConnectableImpl

	void setup() {
		restTemplateMock = Mock()
		s3GenderizeAnswersStoreProviderMock = Mock()
		runGenderizeAnswersStoreProviderMock = Mock()
		genderizeClientConnectableImpl = new GenderizeClientConnectableImpl(URL, '', restTemplateMock, s3GenderizeAnswersStoreProviderMock,
				runGenderizeAnswersStoreProviderMock)
	}

	void "returns NameGender when response was valid, then returns cache response"() {
		when:
		NameGenderDTO nameGender = genderizeClientConnectableImpl.getNameGender(NAME)

		then:
		1 * restTemplateMock.getForEntity(REQUEST_URL, NameGenderDTO, NAME) >> ResponseEntity
				.ok(new NameGenderDTO(name: NAME, gender: GENDER, probability: 1.0))
		1 * s3GenderizeAnswersStoreProviderMock.ifAvailable(_ as Consumer)
		0 * _
		nameGender.name == NAME
		nameGender.gender == 'male'

		when: 'another call is performed'
		NameGenderDTO nameGenderCached = genderizeClientConnectableImpl.getNameGender(NAME)

		then: 'the same object is returned'
		0 * _
		nameGenderCached == nameGender
	}

	void "gets null when gender was null in response"() {
		when:
		NameGenderDTO nameGender = genderizeClientConnectableImpl.getNameGender(NAME_PRODUCING_NULL_GENDER)

		then:
		1 * restTemplateMock.getForEntity(REQUEST_URL, NameGenderDTO, NAME_PRODUCING_NULL_GENDER) >> ResponseEntity
				.ok(new NameGenderDTO(name: NAME_PRODUCING_NULL_GENDER, gender: null, probability: 1.0))
		1 * runGenderizeAnswersStoreProviderMock.ifAvailable(_ as Consumer)
		0 * _
		nameGender == null

		when:
		nameGender = genderizeClientConnectableImpl.getNameGender(NAME_PRODUCING_NULL_GENDER)

		then:
		0 * _
		nameGender == null
	}

	void "gets null when probability was null in response"() {
		when:
		NameGenderDTO nameGender = genderizeClientConnectableImpl.getNameGender(NAME_PRODUCING_NULL_GENDER)

		then:
		1 * restTemplateMock.getForEntity(REQUEST_URL, NameGenderDTO, NAME_PRODUCING_NULL_GENDER) >> ResponseEntity
				.ok(new NameGenderDTO(name: NAME_PRODUCING_NULL_GENDER, gender: GENDER, probability: null))
		1 * runGenderizeAnswersStoreProviderMock.ifAvailable(_ as Consumer)
		0 * _
		nameGender == null

		when:
		nameGender = genderizeClientConnectableImpl.getNameGender(NAME_PRODUCING_NULL_GENDER)

		then:
		0 * _
		nameGender == null
	}

	void "gets null when API was not there"() {
		when:
		NameGenderDTO nameGender = genderizeClientConnectableImpl.getNameGender(NAME_PRODUCING_404)

		then:
		1 * restTemplateMock.getForEntity(REQUEST_URL, NameGenderDTO, NAME_PRODUCING_404) >> ResponseEntity.notFound()
		nameGender == null
	}

	void "passes API key when it is set"() {
		given:
		genderizeClientConnectableImpl = new GenderizeClientConnectableImpl(URL, API_KEY, restTemplateMock, s3GenderizeAnswersStoreProviderMock,
				runGenderizeAnswersStoreProviderMock)

		when:
		NameGenderDTO nameGender = genderizeClientConnectableImpl.getNameGender(NAME)

		then:
		1 * restTemplateMock.getForEntity("$REQUEST_URL&apikey={apikey}", NameGenderDTO, NAME, API_KEY) >> ResponseEntity
				.ok(new NameGenderDTO(name: NAME, gender: GENDER, probability: 1.0))
		1 * s3GenderizeAnswersStoreProviderMock.ifAvailable(_ as Consumer)
		0 * _
		nameGender.gender == GENDER
	}

	void "does not call API after limit is reached, until it resets"() {
		when:
		NameGenderDTO nameGender = genderizeClientConnectableImpl.getNameGender(NAME)
		NameGenderDTO otherNameGender = genderizeClientConnectableImpl.getNameGender(NAME_PRODUCING_404)

		then:
		1 * restTemplateMock.getForEntity(REQUEST_URL, NameGenderDTO, NAME) >> { throw tooManyRequests(resetSeconds) }
		0 * _
		nameGender == null
		otherNameGender == null

		where:
		resetSeconds << ['1627', null]
	}

	void "calls API again for the same name after limit resets"() {
		when:
		NameGenderDTO nameGender = genderizeClientConnectableImpl.getNameGender(NAME)
		NameGenderDTO nameGenderAfterReset = genderizeClientConnectableImpl.getNameGender(NAME)

		then:
		2 * restTemplateMock.getForEntity(REQUEST_URL, NameGenderDTO, NAME) >> { throw tooManyRequests('0') } >> ResponseEntity
				.ok(new NameGenderDTO(name: NAME, gender: GENDER, probability: 1.0))
		1 * s3GenderizeAnswersStoreProviderMock.ifAvailable(_ as Consumer)
		0 * _
		nameGender == null
		nameGenderAfterReset.gender == GENDER
	}

	void "gets null for other errors, and keeps calling API"() {
		when:
		NameGenderDTO nameGender = genderizeClientConnectableImpl.getNameGender(NAME)
		NameGenderDTO nameGenderAfterError = genderizeClientConnectableImpl.getNameGender(NAME)

		then:
		2 * restTemplateMock.getForEntity(REQUEST_URL, NameGenderDTO, NAME) >> { throw error } >> ResponseEntity
				.ok(new NameGenderDTO(name: NAME, gender: GENDER, probability: 1.0))
		1 * s3GenderizeAnswersStoreProviderMock.ifAvailable(_ as Consumer)
		0 * _
		nameGender == null
		nameGenderAfterError.gender == GENDER

		where:
		error << [HttpClientErrorException.create(HttpStatus.UNAUTHORIZED, '', new HttpHeaders(), null, null), new ResourceAccessException('timeout')]
	}

	void "saves answers for all runs when they are certain enough, or too uncertain to ever be, and others for this run"() {
		given:
		S3GenderizeAnswersStore s3GenderizeAnswersStoreMock = Mock()
		RunGenderizeAnswersStore runGenderizeAnswersStoreMock = Mock()
		NameGenderDTO nameGender = new NameGenderDTO(name: NAME, gender: gender, probability: probability)

		when:
		genderizeClientConnectableImpl.getNameGender(NAME)

		then:
		1 * restTemplateMock.getForEntity(REQUEST_URL, NameGenderDTO, NAME) >> ResponseEntity.ok(nameGender)
		saves * s3GenderizeAnswersStoreProviderMock.ifAvailable(_ as Consumer) >> { Consumer consumer -> consumer.accept(s3GenderizeAnswersStoreMock) }
		saves * s3GenderizeAnswersStoreMock.save(NAME, nameGender)
		(1 - saves) * runGenderizeAnswersStoreProviderMock.ifAvailable(_ as Consumer) >> { Consumer consumer ->
			consumer.accept(runGenderizeAnswersStoreMock)
		}
		(1 - saves) * runGenderizeAnswersStoreMock.save(NAME, nameGender)
		0 * _

		where:
		gender | probability | saves
		GENDER | 1.0f        | 1
		GENDER | 0.95f       | 1
		GENDER | 0.94f       | 0
		GENDER | 0.9f        | 0
		GENDER | 0.89f       | 1
		GENDER | null        | 0
		null   | 0.0f        | 1
	}

	void "does not call API for saved answers"() {
		given:
		S3GenderizeAnswersStore s3GenderizeAnswersStoreMock = Mock()
		RunGenderizeAnswersStore runGenderizeAnswersStoreMock = Mock()
		NameGenderDTO runNameGender = new NameGenderDTO(name: 'Robin', gender: GENDER, probability: 0.92f)
		NameGenderDTO savedNameGender = new NameGenderDTO(name: NAME, gender: GENDER, probability: 1.0)

		when:
		genderizeClientConnectableImpl.afterPropertiesSet()
		NameGenderDTO nameGender = genderizeClientConnectableImpl.getNameGender(NAME)
		NameGenderDTO otherNameGender = genderizeClientConnectableImpl.getNameGender('Robin')

		then:
		1 * s3GenderizeAnswersStoreProviderMock.ifAvailable(_ as Consumer) >> { Consumer consumer -> consumer.accept(s3GenderizeAnswersStoreMock) }
		1 * s3GenderizeAnswersStoreMock.answers >> [(NAME): savedNameGender]
		1 * runGenderizeAnswersStoreProviderMock.ifAvailable(_ as Consumer) >> { Consumer consumer -> consumer.accept(runGenderizeAnswersStoreMock) }
		1 * runGenderizeAnswersStoreMock.answers >> [(NAME): runNameGender, Robin: runNameGender]
		0 * _
		nameGender == savedNameGender
		otherNameGender == runNameGender
	}

	void "another call to API is postponed"() {
		given:
		long startInMilliseconds = System.currentTimeMillis()

		when:
		genderizeClientConnectableImpl.getNameGender(NAME)
		genderizeClientConnectableImpl.getNameGender(NAME_PRODUCING_NULL_GENDER)
		long endInMillis = System.currentTimeMillis()

		then:
		startInMilliseconds + genderizeClientConnectableImpl.MINIMAL_INTERVAL <= endInMillis
	}

	private static HttpClientErrorException tooManyRequests(String resetSeconds) {
		HttpHeaders httpHeaders = new HttpHeaders()
		httpHeaders.add('X-Rate-Limit-Limit', '10')
		if (resetSeconds != null) {
			httpHeaders.add('X-Rate-Limit-Reset', resetSeconds)
		}
		HttpClientErrorException.create(HttpStatus.TOO_MANY_REQUESTS, '', httpHeaders, null, null)
	}

}
