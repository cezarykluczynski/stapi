package com.cezarykluczynski.stapi.etl.wordpress.connector;

import com.cezarykluczynski.stapi.etl.wordpress.api.enums.WordPressSource;
import com.cezarykluczynski.stapi.etl.wordpress.configuration.WordPressSourcesProperties;
import com.cezarykluczynski.stapi.etl.wordpress.connector.dto.WordPressPageResponse;
import com.cezarykluczynski.stapi.etl.wordpress.connector.dto.WordPressPagedResponse;
import com.cezarykluczynski.stapi.etl.wordpress.service.WordPressSourceConfigurationProvider;
import com.google.common.collect.Lists;
import com.google.common.collect.Maps;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.List;
import java.util.Map;

@Service
@Slf4j
public class WordPressConnector {

	static final String PAGES_UNDER_PAGE = "/pages?parent={parent}&page={page}";
	private static final String NEXT_LINK_RELATION = "rel=\"next\"";
	private static final int RETRY_COUNT = 5;

	private final Map<WordPressSource, Long> lastCallTimes = Maps.newHashMap();

	private final RestClient restClient;

	private final WordPressSourceConfigurationProvider wordPressSourceConfigurationProvider;

	public WordPressConnector(WordPressSourcesProperties wordPressSourcesProperties, WordPressRestClientFactory wordPressRestClientFactory,
			WordPressSourceConfigurationProvider wordPressSourceConfigurationProvider) {
		restClient = wordPressRestClientFactory.createForUrl(wordPressSourcesProperties.getStarTrekCards().getApiUrl());
		this.wordPressSourceConfigurationProvider = wordPressSourceConfigurationProvider;
		configure();
	}

	private void configure() {
		lastCallTimes.put(WordPressSource.STAR_TREK_CARDS, 0L);
	}

	public WordPressPagedResponse getPagesUnderPage(String pageId, Integer pageNumber, WordPressSource wordPressSource) {
		return privateGetPagesUnderPage(pageId, pageNumber, wordPressSource, 1);
	}

	private WordPressPagedResponse privateGetPagesUnderPage(String pageId, Integer pageNumber, WordPressSource wordPressSource,
			int tryNumber) {
		long interval = wordPressSourceConfigurationProvider.provideFor(wordPressSource).getMinimalInterval();
		long startTime = System.currentTimeMillis();
		long diff = startTime - lastCallTimes.get(wordPressSource);

		if (diff < interval) {
			try {
				Thread.sleep(interval - diff);
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
			}
		}

		ResponseEntity<WordPressPageResponse[]> responseEntity;

		try {
			responseEntity = restClient.get()
					.uri(PAGES_UNDER_PAGE, pageId, pageNumber)
					.retrieve()
					.toEntity(WordPressPageResponse[].class);
			lastCallTimes.put(wordPressSource, System.currentTimeMillis());
		} catch (HttpMessageNotReadableException | RestClientException e) {
			lastCallTimes.put(wordPressSource, System.currentTimeMillis());
			if (e instanceof HttpClientErrorException || tryNumber > RETRY_COUNT) {
				throw e;
			} else {
				return privateGetPagesUnderPage(pageId, pageNumber, wordPressSource, tryNumber + 1);
			}
		}

		return toPagedResponse(responseEntity);
	}

	private static WordPressPagedResponse toPagedResponse(ResponseEntity<WordPressPageResponse[]> responseEntity) {
		WordPressPageResponse[] body = responseEntity.getBody();
		List<WordPressPageResponse> pages = body == null ? Lists.newArrayList() : Lists.newArrayList(body);
		return new WordPressPagedResponse(pages, hasNextLink(responseEntity.getHeaders()));
	}

	private static boolean hasNextLink(HttpHeaders httpHeaders) {
		List<String> linkHeaders = httpHeaders.get(HttpHeaders.LINK);
		return linkHeaders != null && linkHeaders.stream()
				.flatMap(linkHeader -> Lists.newArrayList(linkHeader.split(",")).stream())
				.anyMatch(link -> link.contains(NEXT_LINK_RELATION));
	}

}
