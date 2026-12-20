package com.cezarykluczynski.stapi.etl.title.creation.processor.list

import com.cezarykluczynski.stapi.etl.mediawiki.api.dto.PageSection
import com.cezarykluczynski.stapi.etl.mediawiki.dto.Page
import com.cezarykluczynski.stapi.util.tool.RandomUtil
import com.google.common.collect.Lists
import spock.lang.Specification

class TitleListPageProcessorTest extends Specification {

	private TitleListSectionProcessor titleListSectionProcessorMock

	private TitleListPageProcessor titleListPageProcessor

	void setup() {
		titleListSectionProcessorMock = Mock()
		titleListPageProcessor = new TitleListPageProcessor(titleListSectionProcessorMock)
	}

	void "parses page"() {
		given:

		PageSection pageSectionToFilterOut1 = createPageSection(2, null)
		PageSection pageSectionToFilterOut2 = createPageSection(3, RandomUtil.randomItem(TitleListPageProcessor.PAGE_SECTIONS_TO_FILTER_OUT))
		PageSection pageSection1 = createPageSection(3, 'title 1')
		Page page = new Page(
				title: 'Klingon ranks',
				sections: Lists.newArrayList(pageSectionToFilterOut1, pageSectionToFilterOut2, pageSection1)
		)

		when:
		titleListPageProcessor.process(page)

		then:
		1 * titleListSectionProcessorMock.process(page, pageSection1, 'Klingon', 0)
		0 * _
	}

	void "finds titles on different levels, and skips subsections of filtered out sections"() {
		given:
		PageSection general = createPageSection(2, 'General')
		PageSection ensign = createPageSection(2, 'Ensign')
		PageSection navarch = createPageSection(3, 'Navarch')
		Page page = new Page(title: 'Bajoran ranks', sections: [
				general,
				ensign,
				createPageSection(2, 'Enlisted personnel'),
				createPageSection(2, 'Titles and positions'),
				navarch,
				createPageSection(2, 'Appendices'),
				createPageSection(3, 'Apocrypha')
		])

		when:
		titleListPageProcessor.process(page)

		then:
		1 * titleListSectionProcessorMock.process(page, general, 'Bajoran', 0)
		1 * titleListSectionProcessorMock.process(page, ensign, 'Bajoran', 1)
		1 * titleListSectionProcessorMock.process(page, navarch, 'Bajoran', 2)
		0 * _
	}

	private static PageSection createPageSection(int level, String text) {
		new PageSection(level: level, text: text)
	}

}
