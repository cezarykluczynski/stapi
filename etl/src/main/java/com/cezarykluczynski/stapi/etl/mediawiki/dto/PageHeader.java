package com.cezarykluczynski.stapi.etl.mediawiki.dto;

import com.cezarykluczynski.stapi.etl.mediawiki.api.enums.MediaWikiSource;
import com.google.common.collect.Lists;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.List;

@Data
@EqualsAndHashCode
public class PageHeader {

	private Long pageId;

	private String title;

	private MediaWikiSource mediaWikiSource;

	/**
	 * Only known for pages in a redirect path, which can be in other categories than the page they redirect to.
	 */
	@EqualsAndHashCode.Exclude
	private List<CategoryHeader> categories = Lists.newArrayList();

}
