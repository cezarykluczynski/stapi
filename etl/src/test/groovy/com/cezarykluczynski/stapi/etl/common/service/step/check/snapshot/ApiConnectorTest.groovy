package com.cezarykluczynski.stapi.etl.common.service.step.check.snapshot

import spock.lang.Specification
import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper

import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration

class ApiConnectorTest extends Specification {

	static final String URL = 'https://stapi.co/api/v2/rest/staff?uid=STMA0000000001'

	HttpClient httpClientMock
	HttpResponse<String> httpResponseMock
	ApiConnector apiConnector

	void setup() {
		httpClientMock = Mock()
		httpResponseMock = Mock()
		apiConnector = new ApiConnector(JsonMapper.builder().build(), httpClientMock, Duration.ofMillis(1))
	}

	void "reads JSON"() {
		when:
		JsonNode jsonNode = apiConnector.get(URL)

		then:
		1 * httpClientMock.send(_ as HttpRequest, _) >> { HttpRequest httpRequest, HttpResponse.BodyHandler<String> bodyHandler ->
			assert httpRequest.uri() == URI.create(URL)
			httpResponseMock
		}
		httpResponseMock.statusCode() >> 200
		httpResponseMock.body() >> '{"staff": {"name": "Gene Roddenberry"}}'
		jsonNode.path('staff').path('name').asString() == 'Gene Roddenberry'
	}

	void "tries again after connection errors, server errors, and responses that are not JSON"() {
		when:
		JsonNode jsonNode = apiConnector.get(URL)

		then:
		4 * httpClientMock.send(_, _) >> { throw new IOException('reset') } >> httpResponseMock >> httpResponseMock >> httpResponseMock
		httpResponseMock.statusCode() >>> [503, 503, 200, 200, 200, 200]
		httpResponseMock.body() >>> ['<html>', '{"ok": true}']
		jsonNode.path('ok').asBoolean()
	}

	void "throws exception with the last failure when all attempts failed"() {
		given:
		IOException ioException = new IOException('reset')

		when:
		apiConnector.get(URL)

		then:
		4 * httpClientMock.send(_, _) >> { throw ioException }
		ApiSnapshotException apiSnapshotException = thrown(ApiSnapshotException)
		apiSnapshotException.cause == ioException
	}

	void "does not try again when the API does not have the resource"() {
		when:
		apiConnector.get(URL)

		then:
		1 * httpClientMock.send(_, _) >> httpResponseMock
		httpResponseMock.statusCode() >> 404
		ApiRecordNotFoundException apiRecordNotFoundException = thrown(ApiRecordNotFoundException)
		apiRecordNotFoundException.message.endsWith('status 404')
	}

	void "keeps the interrupted status"() {
		when:
		apiConnector.get(URL)

		then:
		1 * httpClientMock.send(_, _) >> { throw new InterruptedException() }
		thrown(ApiSnapshotException)
		Thread.interrupted()
	}

}
