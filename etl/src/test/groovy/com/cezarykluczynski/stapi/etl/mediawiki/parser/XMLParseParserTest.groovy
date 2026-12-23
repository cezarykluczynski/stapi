package com.cezarykluczynski.stapi.etl.mediawiki.parser

import com.cezarykluczynski.stapi.etl.mediawiki.dto.CategoryHeader
import com.cezarykluczynski.stapi.etl.mediawiki.dto.Page
import com.cezarykluczynski.stapi.util.exception.StapiRuntimeException
import com.google.common.collect.Lists
import org.jsoup.Jsoup
import spock.lang.Specification

class XMLParseParserTest extends Specification {

	private static final String TITLE = 'Patrick Stewart'
	private static final Long PAGE_ID = 2501
	private static final String CATEGORY_1 = 'Performers'
	private static final String CATEGORY_2 = 'TNG_performers'
	private static final String HTML = '<div>this is html</div>'

	private static final String XML = """
		<api>
			<parse title="${TITLE}" pageid="${PAGE_ID}">
				<categories>
					<cl sortkey="Stewart, Patrick" missing="" xml:space="preserve">${CATEGORY_1}</cl>
					<cl sortkey="Stewart, Patrick" missing="" xml:space="preserve">${CATEGORY_2}</cl>
				</categories>
				<parsetree xml:space="preserve">&lt;root&gt;&lt;/root&gt;</parsetree>
				<text xml:space="preserve">&lt;div&gt;this is html&lt;/div&gt;</text>
			</parse>
		</api>
"""
	private static final String XML_WITHOUT_PAGE_ID_AND_PARSETREE = """
		<api>
			<parse title="${TITLE}">
				<categories>
					<cl sortkey="Stewart, Patrick" missing="" xml:space="preserve">${CATEGORY_1}</cl>
					<cl sortkey="Stewart, Patrick" missing="" xml:space="preserve">${CATEGORY_2}</cl>
				</categories>
			</parse>
		</api>
"""

	void "converts XML to Page"() {
		given:
		Page expectedPage = new Page(
				pageId: PAGE_ID,
				title: TITLE,
				categories: Lists.newArrayList(
						new CategoryHeader(title: CATEGORY_1),
						new CategoryHeader(title: CATEGORY_2)
				),
				htmlDocument: Jsoup.parse(HTML)
		)

		when:
		Page page = new XMLParseParser(XML).page

		then:
		page.pageId == expectedPage.pageId
		page.title == expectedPage.title
		page.htmlDocument.toString() == expectedPage.htmlDocument.toString()
		page.categories == expectedPage.categories
	}

	void "tolerate XML with missing page id and no parseetree"() {
		given:
		Page expectedPage = new Page(
				title: TITLE,
				categories: Lists.newArrayList(
						new CategoryHeader(title: CATEGORY_1),
						new CategoryHeader(title: CATEGORY_2)
				)
		)

		when:
		Page page = new XMLParseParser(XML_WITHOUT_PAGE_ID_AND_PARSETREE).page

		then:
		page == expectedPage
	}

	void "parses page with more escaped characters than Java allows by default"() {
		given:
		String escaped = '&lt;' * 100001
		String xml = "<api><parse title=\"${TITLE}\"><text>${escaped}</text><wikitext>text</wikitext></parse></api>"

		when:
		Page page = new XMLParseParser(xml).page

		then:
		page.title == TITLE
		page.wikitext == 'text'
		page.htmlDocument.text().length() == 100001
	}

	void "does not allow document types"() {
		when:
		new XMLParseParser('<!DOCTYPE api [<!ENTITY e "e">]><api><parse title="&e;"/></api>')

		then:
		thrown(StapiRuntimeException)
	}

	void "convert exceptions to runtime exceptions"() {
		when:
		new XMLParseParser('').page

		then:
		thrown(StapiRuntimeException)
	}

}
