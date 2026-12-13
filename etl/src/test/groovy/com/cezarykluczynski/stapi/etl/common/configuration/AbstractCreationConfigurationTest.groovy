package com.cezarykluczynski.stapi.etl.common.configuration

import com.cezarykluczynski.stapi.etl.mediawiki.dto.PageHeader
import com.google.common.collect.Lists
import org.springframework.batch.infrastructure.item.support.ListItemReader
import spock.lang.Specification

import java.util.stream.Collectors

abstract class AbstractCreationConfigurationTest extends Specification {

	protected static List<PageHeader> createListWithPageHeaderTitle(String title) {
		Lists.newArrayList(new PageHeader(title: title))
	}

	protected static List<String> pageHeaderReaderToList(ListItemReader<PageHeader> listItemReader) {
		List<String> pageHeaderList = Lists.newArrayList()

		while (true) {
			PageHeader pageHeader = listItemReader.read()

			if (pageHeader == null) {
				break
			}

			pageHeaderList.add pageHeader.title
		}

		pageHeaderList
	}

	protected static List<String> pageHeaderListToPageTitleList(List<PageHeader> pageHeaderList) {
		pageHeaderList.stream()
				.map { it.title }
				.collect(Collectors.toList())
	}

}
