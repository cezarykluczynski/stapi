package com.cezarykluczynski.stapi.etl.wordpress.connector.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class WordPressPageResponse {

	private Long id;

	private String slug;

	private WordPressRenderedText title;

	private WordPressRenderedText content;

}
