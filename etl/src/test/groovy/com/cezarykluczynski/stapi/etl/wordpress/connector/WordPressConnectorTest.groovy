package com.cezarykluczynski.stapi.etl.wordpress.connector

import com.cezarykluczynski.stapi.etl.wordpress.api.enums.WordPressSource
import com.cezarykluczynski.stapi.etl.wordpress.configuration.WordPressSourceProperties
import com.cezarykluczynski.stapi.etl.wordpress.configuration.WordPressSourcesProperties
import com.cezarykluczynski.stapi.etl.wordpress.connector.dto.WordPressPageResponse
import com.cezarykluczynski.stapi.etl.wordpress.connector.dto.WordPressPagedResponse
import com.cezarykluczynski.stapi.etl.wordpress.service.WordPressSourceConfigurationProvider
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.client.HttpClientErrorException
import org.springframework.web.client.HttpServerErrorException
import org.springframework.web.client.RestClient
import spock.lang.Specification

class WordPressConnectorTest extends Specification {

	private static final WordPressSource SOURCE = WordPressSource.STAR_TREK_CARDS
	private static final String API_URL = 'API_URL'
	private static final String PAGE_ID = 'PAGE_ID'
	private static final Integer PAGE_NUMBER = 1
	private static final String NEXT_LINK = '<http://example.com/wp-json/wp/v2/pages?parent=1&page=2>; rel="next"'
	private static final String PREVIOUS_LINK = '<http://example.com/wp-json/wp/v2/pages?parent=1&page=1>; rel="prev"'

	private WordPressSourcesProperties wordPressSourcesPropertiesMock

	private WordPressRestClientFactory wordPressRestClientFactoryMock

	private WordPressSourceConfigurationProvider wordPressSourceConfigurationProviderMock

	private RestClient restClientMock

	private RestClient.RequestHeadersUriSpec requestHeadersUriSpecMock

	private RestClient.RequestHeadersSpec requestHeadersSpecMock

	private RestClient.ResponseSpec responseSpecMock

	private WordPressSourceProperties wordPressSourcePropertiesMock

	private WordPressConnector wordPressConnector

	void setup() {
		wordPressSourcesPropertiesMock = Mock()
		wordPressRestClientFactoryMock = Mock()
		wordPressSourceConfigurationProviderMock = Mock()
		restClientMock = Mock()
		requestHeadersUriSpecMock = Mock()
		requestHeadersSpecMock = Mock()
		responseSpecMock = Mock()
		wordPressSourcePropertiesMock = Mock()
	}

	void "creates client on connector construction"() {
		given:
		WordPressSourceProperties starTrekCardsWordPressSourceProperties = Mock()

		when:
		wordPressConnector = new WordPressConnector(wordPressSourcesPropertiesMock, wordPressRestClientFactoryMock,
				wordPressSourceConfigurationProviderMock)

		then:
		1 * wordPressSourcesPropertiesMock.starTrekCards >> starTrekCardsWordPressSourceProperties
		1 * starTrekCardsWordPressSourceProperties.apiUrl >> API_URL
		1 * wordPressRestClientFactoryMock.createForUrl(API_URL) >> restClientMock
		0 * _
		wordPressConnector.restClient == restClientMock
	}

	void "gets paged response with next page available"() {
		given:
		setUpConnector()
		WordPressPageResponse wordPressPageResponse = new WordPressPageResponse()
		HttpHeaders httpHeaders = new HttpHeaders()
		httpHeaders.add(HttpHeaders.LINK, "${PREVIOUS_LINK}, ${NEXT_LINK}")
		ResponseEntity<WordPressPageResponse[]> responseEntity = new ResponseEntity<>([wordPressPageResponse] as WordPressPageResponse[],
				httpHeaders, HttpStatus.OK)

		when:
		WordPressPagedResponse wordPressPagedResponse = wordPressConnector.getPagesUnderPage(PAGE_ID, PAGE_NUMBER, SOURCE)

		then:
		1 * wordPressSourceConfigurationProviderMock.provideFor(SOURCE) >> wordPressSourcePropertiesMock
		1 * wordPressSourcePropertiesMock.minimalInterval >> 0
		1 * restClientMock.get() >> requestHeadersUriSpecMock
		1 * requestHeadersUriSpecMock.uri(WordPressConnector.PAGES_UNDER_PAGE, PAGE_ID, PAGE_NUMBER) >> requestHeadersSpecMock
		1 * requestHeadersSpecMock.retrieve() >> responseSpecMock
		1 * responseSpecMock.toEntity(WordPressPageResponse[]) >> responseEntity
		0 * _
		wordPressPagedResponse.pages == [wordPressPageResponse]
		wordPressPagedResponse.nextPageAvailable
	}

	void "gets paged response without next page available"() {
		given:
		setUpConnector()
		HttpHeaders httpHeaders = new HttpHeaders()
		httpHeaders.add(HttpHeaders.LINK, PREVIOUS_LINK)
		ResponseEntity<WordPressPageResponse[]> responseEntity = new ResponseEntity<>(null, httpHeaders, HttpStatus.OK)

		when:
		WordPressPagedResponse wordPressPagedResponse = wordPressConnector.getPagesUnderPage(PAGE_ID, PAGE_NUMBER, SOURCE)

		then:
		1 * wordPressSourceConfigurationProviderMock.provideFor(SOURCE) >> wordPressSourcePropertiesMock
		1 * wordPressSourcePropertiesMock.minimalInterval >> 0
		1 * restClientMock.get() >> requestHeadersUriSpecMock
		1 * requestHeadersUriSpecMock.uri(WordPressConnector.PAGES_UNDER_PAGE, PAGE_ID, PAGE_NUMBER) >> requestHeadersSpecMock
		1 * requestHeadersSpecMock.retrieve() >> responseSpecMock
		1 * responseSpecMock.toEntity(WordPressPageResponse[]) >> responseEntity
		0 * _
		wordPressPagedResponse.pages.empty
		!wordPressPagedResponse.nextPageAvailable
	}

	void "retries when server error was encountered"() {
		given:
		setUpConnector()
		ResponseEntity<WordPressPageResponse[]> responseEntity = new ResponseEntity<>([] as WordPressPageResponse[], HttpStatus.OK)

		when:
		WordPressPagedResponse wordPressPagedResponse = wordPressConnector.getPagesUnderPage(PAGE_ID, PAGE_NUMBER, SOURCE)

		then:
		1 * wordPressSourceConfigurationProviderMock.provideFor(SOURCE) >> wordPressSourcePropertiesMock
		1 * wordPressSourcePropertiesMock.minimalInterval >> 0
		1 * restClientMock.get() >> requestHeadersUriSpecMock
		1 * requestHeadersUriSpecMock.uri(WordPressConnector.PAGES_UNDER_PAGE, PAGE_ID, PAGE_NUMBER) >> requestHeadersSpecMock
		1 * requestHeadersSpecMock.retrieve() >> responseSpecMock
		1 * responseSpecMock.toEntity(WordPressPageResponse[]) >> {
			throw new HttpServerErrorException(HttpStatus.INTERNAL_SERVER_ERROR)
		}

		then:
		1 * wordPressSourceConfigurationProviderMock.provideFor(SOURCE) >> wordPressSourcePropertiesMock
		1 * wordPressSourcePropertiesMock.minimalInterval >> 0
		1 * restClientMock.get() >> requestHeadersUriSpecMock
		1 * requestHeadersUriSpecMock.uri(WordPressConnector.PAGES_UNDER_PAGE, PAGE_ID, PAGE_NUMBER) >> requestHeadersSpecMock
		1 * requestHeadersSpecMock.retrieve() >> responseSpecMock
		1 * responseSpecMock.toEntity(WordPressPageResponse[]) >> responseEntity
		0 * _
		wordPressPagedResponse.pages.empty
		!wordPressPagedResponse.nextPageAvailable
	}

	void "rethrows server error when retries are exhausted"() {
		given:
		setUpConnector()

		when:
		wordPressConnector.getPagesUnderPage(PAGE_ID, PAGE_NUMBER, SOURCE)

		then:
		6 * wordPressSourceConfigurationProviderMock.provideFor(SOURCE) >> wordPressSourcePropertiesMock
		6 * wordPressSourcePropertiesMock.minimalInterval >> 0
		6 * restClientMock.get() >> requestHeadersUriSpecMock
		6 * requestHeadersUriSpecMock.uri(WordPressConnector.PAGES_UNDER_PAGE, PAGE_ID, PAGE_NUMBER) >> requestHeadersSpecMock
		6 * requestHeadersSpecMock.retrieve() >> responseSpecMock
		6 * responseSpecMock.toEntity(WordPressPageResponse[]) >> {
			throw new HttpServerErrorException(HttpStatus.INTERNAL_SERVER_ERROR)
		}
		0 * _
		thrown(HttpServerErrorException)
	}

	void "does not retry when client error was encountered"() {
		given:
		setUpConnector()

		when:
		wordPressConnector.getPagesUnderPage(PAGE_ID, PAGE_NUMBER, SOURCE)

		then:
		1 * wordPressSourceConfigurationProviderMock.provideFor(SOURCE) >> wordPressSourcePropertiesMock
		1 * wordPressSourcePropertiesMock.minimalInterval >> 0
		1 * restClientMock.get() >> requestHeadersUriSpecMock
		1 * requestHeadersUriSpecMock.uri(WordPressConnector.PAGES_UNDER_PAGE, PAGE_ID, PAGE_NUMBER) >> requestHeadersSpecMock
		1 * requestHeadersSpecMock.retrieve() >> responseSpecMock
		1 * responseSpecMock.toEntity(WordPressPageResponse[]) >> {
			throw new HttpClientErrorException(HttpStatus.NOT_FOUND)
		}
		0 * _
		thrown(HttpClientErrorException)
	}

	private void setUpConnector() {
		WordPressSourceProperties starTrekCardsWordPressSourceProperties = Mock()
		starTrekCardsWordPressSourceProperties.apiUrl >> API_URL
		wordPressSourcesPropertiesMock.starTrekCards >> starTrekCardsWordPressSourceProperties
		wordPressRestClientFactoryMock.createForUrl(API_URL) >> restClientMock
		wordPressConnector = new WordPressConnector(wordPressSourcesPropertiesMock, wordPressRestClientFactoryMock,
				wordPressSourceConfigurationProviderMock)
	}

}
