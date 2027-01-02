package com.cezarykluczynski.stapi.etl.template.common.service

import com.cezarykluczynski.stapi.etl.mediawiki.api.WikitextApi
import com.cezarykluczynski.stapi.etl.mediawiki.api.dto.PageSection
import com.cezarykluczynski.stapi.etl.mediawiki.dto.Page
import com.cezarykluczynski.stapi.model.external_link.entity.ExternalLink
import spock.lang.Specification
import spock.lang.Unroll

class ExternalLinksExtractorTest extends Specification {

	private static final String WIKITEXT = 'WIKITEXT'

	private WikitextApi wikitextApiMock
	private ExternalLinkFilter externalLinkFilterMock
	private ExternalLinksExtractor externalLinksExtractor

	void setup() {
		wikitextApiMock = Mock()
		externalLinkFilterMock = Mock()
		externalLinksExtractor = new ExternalLinksExtractor(wikitextApiMock, externalLinkFilterMock)
	}

	void "returns no links when there is no external links section"() {
		when:
		List<ExternalLink> externalLinks = externalLinksExtractor.extractPersonLinks(new Page())

		then:
		0 * _
		externalLinks.empty
	}

	@Unroll('returns no links from section with anchor #anchor')
	void "returns no links from other sections"() {
		given:
		Page page = new Page(sections: [new PageSection(anchor: anchor, wikitext: WIKITEXT)])

		when:
		List<ExternalLink> externalLinks = externalLinksExtractor.extractEpisodeOrMovieLinks(page)

		then:
		0 * _
		externalLinks.empty

		where:
		anchor << ['ExternalLinks', 'Links_and_references', null]
	}

	@Unroll('extracts person links from section with anchor #anchor')
	void "extracts person links"() {
		given:
		ExternalLink personLink = new ExternalLink(link: 'person')
		ExternalLink otherLink = new ExternalLink(link: 'other')
		Page page = new Page(sections: [new PageSection(anchor: anchor, wikitext: WIKITEXT)])

		when:
		List<ExternalLink> externalLinks = externalLinksExtractor.extractPersonLinks(page)

		then:
		1 * wikitextApiMock.getExternalLinksFromWikitext(WIKITEXT, page) >> [personLink, otherLink]
		1 * externalLinkFilterMock.isPersonLink(personLink) >> true
		1 * externalLinkFilterMock.isPersonLink(otherLink) >> false
		0 * _
		externalLinks == [personLink]

		where:
		anchor << ['External_links', 'External_link']
	}

	void "extracts episode or movie links from all external links sections"() {
		given:
		ExternalLink episodeLink1 = new ExternalLink(link: 'episode 1')
		ExternalLink episodeLink2 = new ExternalLink(link: 'episode 2')
		ExternalLink otherLink = new ExternalLink(link: 'other')
		Page page = new Page(sections: [
				new PageSection(anchor: 'External_links', wikitext: WIKITEXT),
				new PageSection(anchor: 'External_link', wikitext: 'another')])

		when:
		List<ExternalLink> externalLinks = externalLinksExtractor.extractEpisodeOrMovieLinks(page)

		then:
		1 * wikitextApiMock.getExternalLinksFromWikitext(WIKITEXT, page) >> [episodeLink1, otherLink]
		1 * wikitextApiMock.getExternalLinksFromWikitext('another', page) >> [episodeLink2]
		1 * externalLinkFilterMock.isEpisodeOrMovieLink(episodeLink1) >> true
		1 * externalLinkFilterMock.isEpisodeOrMovieLink(episodeLink2) >> true
		1 * externalLinkFilterMock.isEpisodeOrMovieLink(otherLink) >> false
		0 * _
		externalLinks == [episodeLink1, episodeLink2]
	}

}
