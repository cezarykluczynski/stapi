package com.cezarykluczynski.stapi.etl.wordpress.connector.dto;

import lombok.Value;

import java.util.List;

@Value
public class WordPressPagedResponse {

	List<WordPressPageResponse> pages;

	boolean nextPageAvailable;

}
