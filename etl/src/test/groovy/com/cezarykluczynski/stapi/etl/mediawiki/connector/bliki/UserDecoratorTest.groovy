package com.cezarykluczynski.stapi.etl.mediawiki.connector.bliki

import com.cezarykluczynski.stapi.etl.mediawiki.util.constant.UserAgent
import com.sun.net.httpserver.HttpServer
import spock.lang.Specification

import java.nio.charset.StandardCharsets

class UserDecoratorTest extends Specification {

	private HttpServer httpServer

	private final List<String> userAgents = []

	void setup() {
		httpServer = HttpServer.create(new InetSocketAddress(InetAddress.loopbackAddress, 0), 0)
		httpServer.createContext('/api.php') { exchange ->
			userAgents.add(exchange.requestHeaders.getFirst('User-Agent'))
			byte[] response = '<?xml version="1.0"?><api><query><pages></pages></query></api>'.getBytes(StandardCharsets.UTF_8)
			exchange.responseHeaders.set('Content-Type', 'text/xml; charset=utf-8')
			exchange.sendResponseHeaders(200, response.length)
			exchange.responseBody.withCloseable { it.write(response) }
		}
		httpServer.start()
	}

	void cleanup() {
		httpServer.stop(0)
	}

	void "connector is exposed"() {
		when:
		UserDecorator userDecorator = new UserDecorator('', '', '')

		then:
		userDecorator.connector != null
	}

	void "connector sends STAPI user agent instead of bliki's"() {
		given:
		UserDecorator userDecorator = new UserDecorator('', '', "http://localhost:${httpServer.address.port}/api.php")

		when:
		userDecorator.connector.queryInfo(userDecorator, ['Title'])

		then:
		userAgents == [UserAgent.VALUE]
	}

}
