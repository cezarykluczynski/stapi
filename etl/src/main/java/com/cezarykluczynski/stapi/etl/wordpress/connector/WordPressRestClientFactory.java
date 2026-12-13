package com.cezarykluczynski.stapi.etl.wordpress.connector;

import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

@Service
class WordPressRestClientFactory {

	private static final String REST_API_PATH = "/wp-json/wp/v2";

	RestClient createForUrl(String baseUrl) {
		return RestClient.builder()
				.baseUrl(StringUtils.removeEnd(baseUrl, "/") + REST_API_PATH)
				.build();
	}

}
