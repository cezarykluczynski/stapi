package com.cezarykluczynski.stapi.etl.wordpress.api;

import com.cezarykluczynski.stapi.etl.wordpress.api.enums.WordPressSource;
import com.cezarykluczynski.stapi.etl.wordpress.connector.WordPressConnector;
import com.cezarykluczynski.stapi.etl.wordpress.connector.WordPressPageMapper;
import com.cezarykluczynski.stapi.etl.wordpress.connector.dto.WordPressPageResponse;
import com.cezarykluczynski.stapi.etl.wordpress.connector.dto.WordPressPagedResponse;
import com.cezarykluczynski.stapi.etl.wordpress.dto.Page;
import com.google.common.collect.Lists;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

@Service
public class WordPressApi {

	private final WordPressConnector wordPressConnector;

	private final WordPressPageMapper wordPressPageMapper;

	public WordPressApi(WordPressConnector wordPressConnector, WordPressPageMapper wordPressPageMapper) {
		this.wordPressConnector = wordPressConnector;
		this.wordPressPageMapper = wordPressPageMapper;
	}

	public List<Page> getAllPagesUnderPage(String pageId, WordPressSource wordPressSource) {
		List<WordPressPageResponse> pageList = Lists.newArrayList();
		int pageNumber = 1;

		while (true) {
			WordPressPagedResponse pagedResponse = wordPressConnector
					.getPagesUnderPage(pageId, pageNumber, wordPressSource);

			pageList.addAll(pagedResponse.getPages());

			if (!pagedResponse.isNextPageAvailable() || pagedResponse.getPages().isEmpty()) {
				break;
			}

			pageNumber++;
		}

		return pageList.stream()
				.map(wordPressPageMapper::map)
				.collect(Collectors.toList());
	}

}
