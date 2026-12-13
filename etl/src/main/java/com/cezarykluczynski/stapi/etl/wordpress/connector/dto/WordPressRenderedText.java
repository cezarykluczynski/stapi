package com.cezarykluczynski.stapi.etl.wordpress.connector.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class WordPressRenderedText {

	private String raw;

	private String rendered;

}
