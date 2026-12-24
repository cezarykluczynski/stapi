package com.cezarykluczynski.stapi.etl.movie.creation.processor

import com.cezarykluczynski.stapi.etl.mediawiki.api.WikitextApi
import com.cezarykluczynski.stapi.etl.mediawiki.api.dto.PageLink
import com.cezarykluczynski.stapi.etl.mediawiki.dto.Page
import com.google.common.collect.Lists
import spock.lang.Specification

class MovieCreditsNamesLinkingProcessorTest extends Specification {

	private static final String PAGE_WIKITEXT = 'PAGE_WIKITEXT'

	private WikitextApi wikitextApiMock

	private MovieCreditsNamesLinkingProcessor movieCreditsNamesLinkingProcessor

	void setup() {
		wikitextApiMock = Mock()
		movieCreditsNamesLinkingProcessor = new MovieCreditsNamesLinkingProcessor(wikitextApiMock)
	}

	void "links names that are linked elsewhere on the page, by title or by description"() {
		given:
		Page page = new Page(wikitext: PAGE_WIKITEXT)
		String castWikitext = '* [[Spock]] &ndash; Leonard Nimoy\n* Gillian &ndash; Catherine Hicks\n* President &ndash; [[Robert Ellenstein]]\n* Crew'

		when:
		String linkedWikitext = movieCreditsNamesLinkingProcessor.process(castWikitext, page)

		then:
		1 * wikitextApiMock.getPageLinksFromWikitext(PAGE_WIKITEXT) >> Lists.newArrayList(
				new PageLink(title: 'Leonard Nimoy'),
				new PageLink(title: 'Catherine Hicks'),
				new PageLink(title: 'Gillian Taylor', description: 'Gillian'))
		1 * wikitextApiMock.getPageLinksFromWikitext('* [[Spock]] ') >> Lists.newArrayList(new PageLink(title: 'Spock'))
		1 * wikitextApiMock.getPageLinksFromWikitext(' Leonard Nimoy') >> Lists.newArrayList()
		1 * wikitextApiMock.getPageLinksFromWikitext('* Gillian ') >> Lists.newArrayList()
		1 * wikitextApiMock.getPageLinksFromWikitext(' Catherine Hicks') >> Lists.newArrayList()
		1 * wikitextApiMock.getPageLinksFromWikitext('* President ') >> Lists.newArrayList()
		1 * wikitextApiMock.getPageLinksFromWikitext(' [[Robert Ellenstein]]') >> Lists.newArrayList(new PageLink(title: 'Robert Ellenstein'))
		0 * _
		linkedWikitext == '* [[Spock]] &ndash; [[Leonard Nimoy|Leonard Nimoy]]\n* [[Gillian Taylor|Gillian]] &ndash; ' +
				'[[Catherine Hicks|Catherine Hicks]]\n* President &ndash; [[Robert Ellenstein]]\n* Crew'
	}

}
