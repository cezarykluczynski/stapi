package com.cezarykluczynski.stapi.etl.common.service.step.check.tool

import com.cezarykluczynski.stapi.etl.mediawiki.api.enums.MediaWikiSource
import com.cezarykluczynski.stapi.etl.mediawiki.connector.bliki.BlikiConnector
import spock.lang.Specification

import java.time.LocalDate

class WikiRevisionReaderTest extends Specification {

	BlikiConnector blikiConnectorMock = Mock()
	WikiRevisionReader wikiRevisionReader = new WikiRevisionReader(blikiConnectorMock)

	void "reads the newest revision of a page"() {
		when:
		String page = wikiRevisionReader.readPage('Trek (magazine)', 0, MediaWikiSource.MEMORY_ALPHA_EN)

		then:
		1 * blikiConnectorMock.readXML({ Map<String, String> params -> params.titles == 'Trek (magazine)' && params.redirects == '1' },
				MediaWikiSource.MEMORY_ALPHA_EN) >> '''<api><query><redirects><r from="Trek (magazine)" to="Trek"/></redirects><pages>
				<page _idx="1" title="Trek"><revisions><rev revid="7" timestamp="2026-12-20T10:00:00Z"><slots><slot
				xml:space="preserve">''\'Trek''\' &amp;lt;!-- a --&amp;gt;
{{sidebar}}</slot></slots></rev></revisions><categories><cl title="Category:Magazines"/><cl title="Category:Trek"/></categories></page></pages>
				</query></api>'''.replace('&amp;', '&')
		0 * _
		page.normalize() == """\
			|Redirected from Trek (magazine) to Trek.
			|Trek, revision 7 of 2026-12-20T10:00:00Z
			|Categories: Category:Magazines, Category:Trek
			|
			|''\'Trek''\' <!-- a -->
			|{{sidebar}}""".stripMargin()
	}

	void "reads an older revision"() {
		when:
		String page = wikiRevisionReader.readPage('Trek', 5, MediaWikiSource.MEMORY_BETA_EN)

		then:
		1 * blikiConnectorMock.readXML({ Map<String, String> params -> params.revids == '5' && !params.containsKey('titles') },
				MediaWikiSource.MEMORY_BETA_EN) >> '<api><query><pages><page title="Trek" missing=""/></pages></query></api>'
		0 * _
		page == 'not found'
	}

	void "reads history with the lines that changed"() {
		when:
		String history = wikiRevisionReader.readHistory('Trek', LocalDate.of(2026, 12, 20), MediaWikiSource.MEMORY_ALPHA_EN)

		then:
		1 * blikiConnectorMock.readXML({ Map<String, String> params -> params.titles == 'Trek' && params.rvend == '2026-12-20T00:00:00Z' },
				MediaWikiSource.MEMORY_ALPHA_EN) >> '''<api><query><pages><page title="Trek"><revisions>
				<rev revid="9" parentid="8" timestamp="2026-12-22T10:00:00Z" size="120" comment="Typo"/>
				<rev revid="8" parentid="7" timestamp="2026-12-21T10:00:00Z" size="121" comment="Pages"/></revisions></page></pages></query></api>'''
		1 * blikiConnectorMock.readXML([action: 'compare', fromrev: '7', torev: '9'], MediaWikiSource.MEMORY_ALPHA_EN) >>
				'''<api><compare fromrevid="7">&lt;tr&gt;&lt;td class="diff-context"&gt;Same&lt;/td&gt;&lt;/tr&gt;&lt;tr&gt;
				&lt;td class="diff-deletedline"&gt;&lt;div&gt;pages = 1&lt;/div&gt;&lt;/td&gt;
				&lt;td class="diff-addedline"&gt;&lt;div&gt;pages = &lt;ins&gt;2&lt;/ins&gt;&lt;/div&gt;&lt;/td&gt;&lt;/tr&gt;</compare></api>'''
		0 * _
		history == '''\
			|revision 9 of 2026-12-22T10:00:00Z, 120 bytes: Typo
			|revision 8 of 2026-12-21T10:00:00Z, 121 bytes: Pages
			|
			|Changed by all of them together:
			|- pages = 1
			|+ pages = 2'''.stripMargin()
	}

	void "tells about unchanged, new and missing pages"() {
		when:
		String history = wikiRevisionReader.readHistory('Trek', LocalDate.of(2026, 12, 20), MediaWikiSource.MEMORY_ALPHA_EN)

		then:
		1 * blikiConnectorMock.readXML(*_) >> "<api><query><pages>$page</pages></query></api>".toString()
		0 * _
		history.endsWith(end)

		where:
		page                                                                           | end
		'<page title="Trek"/>'                                                         | 'so it has not changed.'
		'<page title="Trek" missing=""/>'                                              | 'not found'
		'<page title="Trek"><revisions><rev revid="1" parentid="0"/></revisions></page>' | 'The page was created in the oldest of these revisions.'
	}

	void "knows the wikis"() {
		expect:
		WikiRevisionReader.toSource('MA') == MediaWikiSource.MEMORY_ALPHA_EN
		WikiRevisionReader.toSource('MB') == MediaWikiSource.MEMORY_BETA_EN

		when:
		WikiRevisionReader.toSource('Wikipedia')

		then:
		thrown(IllegalArgumentException)
	}

}
