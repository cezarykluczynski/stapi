package com.cezarykluczynski.stapi.etl.wordpress.connector

import com.cezarykluczynski.stapi.etl.wordpress.connector.dto.WordPressPageResponse
import com.sun.net.httpserver.HttpServer
import org.springframework.http.HttpHeaders
import org.springframework.http.ResponseEntity
import org.springframework.web.client.RestClient
import spock.lang.Specification

import java.nio.charset.StandardCharsets

class WordPressRestClientFactoryTest extends Specification {

	private static final String RESPONSE_BODY = '[{"id":1270,"slug":"slug","title":{"rendered":"Title"},' +
			'"content":{"rendered":"<p>Content</p>","protected":false},"parent":1269}]'
	private static final String NEXT_LINK = '<http://localhost/wp-json/wp/v2/pages?parent=1269&page=2>; rel="next"'

	private HttpServer httpServer

	private String requestedUri

	private WordPressRestClientFactory wordPressRestClientFactory

	void setup() {
		httpServer = HttpServer.create(new InetSocketAddress(InetAddress.loopbackAddress, 0), 0)
		httpServer.createContext('/') { exchange ->
			requestedUri = exchange.requestURI.toString()
			byte[] body = RESPONSE_BODY.getBytes(StandardCharsets.UTF_8)
			exchange.responseHeaders.add(HttpHeaders.CONTENT_TYPE, 'application/json; charset=UTF-8')
			exchange.responseHeaders.add(HttpHeaders.LINK, NEXT_LINK)
			exchange.sendResponseHeaders(200, body.length)
			exchange.responseBody.withCloseable { it.write(body) }
		}
		httpServer.start()
		wordPressRestClientFactory = new WordPressRestClientFactory()
	}

	void cleanup() {
		httpServer.stop(0)
	}

	void "creates client that reads pages from WordPress REST API under base URL with trailing slash"() {
		given:
		RestClient restClient = wordPressRestClientFactory.createForUrl("http://localhost:${httpServer.address.port}/")

		when:
		ResponseEntity<WordPressPageResponse[]> responseEntity = restClient.get()
				.uri(WordPressConnector.PAGES_UNDER_PAGE, '1269', 2)
				.retrieve()
				.toEntity(WordPressPageResponse[])

		then:
		requestedUri == '/wp-json/wp/v2/pages?parent=1269&page=2'
		responseEntity.headers.get(HttpHeaders.LINK) == [NEXT_LINK]
		responseEntity.body.length == 1
		responseEntity.body[0].id == 1270L
		responseEntity.body[0].slug == 'slug'
		responseEntity.body[0].title.rendered == 'Title'
		responseEntity.body[0].title.raw == null
		responseEntity.body[0].content.rendered == '<p>Content</p>'
	}

	void "creates client for base URL without trailing slash"() {
		given:
		RestClient restClient = wordPressRestClientFactory.createForUrl("http://localhost:${httpServer.address.port}")

		when:
		restClient.get()
				.uri(WordPressConnector.PAGES_UNDER_PAGE, '1269', 1)
				.retrieve()
				.toEntity(WordPressPageResponse[])

		then:
		requestedUri == '/wp-json/wp/v2/pages?parent=1269&page=1'
	}

}
