package com.cezarykluczynski.stapi.etl.mediawiki.connector.bliki;

import com.cezarykluczynski.stapi.etl.mediawiki.util.constant.UserAgent;
import info.bliki.api.Connector;
import info.bliki.api.User;
import org.apache.http.HttpHeaders;
import org.apache.http.HttpRequestInterceptor;
import org.apache.http.impl.client.HttpClientBuilder;
import org.apache.http.impl.conn.SystemDefaultRoutePlanner;

import java.net.ProxySelector;

public class UserDecorator extends User {

	public UserDecorator(String name, String password, String mediawikiApiUrl) {
		super(name, password, mediawikiApiUrl);
		// same client settings as bliki's default, but bliki hard-codes its own User-Agent on every request, so it is
		// replaced just before sending
		HttpRequestInterceptor userAgentInterceptor = (request, context) -> request.setHeader(HttpHeaders.USER_AGENT, UserAgent.VALUE);
		connector = new Connector(HttpClientBuilder.create()
				.disableRedirectHandling()
				.setRoutePlanner(new SystemDefaultRoutePlanner(ProxySelector.getDefault()))
				.addInterceptorLast(userAgentInterceptor));
	}

	public Connector getConnector() {
		return connector;
	}

}
