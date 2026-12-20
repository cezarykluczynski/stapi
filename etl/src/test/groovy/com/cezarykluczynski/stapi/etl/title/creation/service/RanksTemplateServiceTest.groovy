package com.cezarykluczynski.stapi.etl.title.creation.service

import com.cezarykluczynski.stapi.etl.mediawiki.api.PageApi
import com.cezarykluczynski.stapi.etl.mediawiki.api.WikitextApiImpl
import com.cezarykluczynski.stapi.etl.mediawiki.api.enums.MediaWikiSource
import com.cezarykluczynski.stapi.etl.mediawiki.dto.Page
import com.cezarykluczynski.stapi.util.constant.TemplateTitle
import spock.lang.Specification

class RanksTemplateServiceTest extends Specification {

	private static final String TEMPLATE_TEXT = '''
		{{Nav
		| name = Ranks
		| title = [[Rank]]s
		| label1 = Fleet
		| list1 =
		* [[Crewman|CRM]]
		* [[Petty officer|PO]]
		|label2 = Army
		|list2 =
		* [[Private|PVT]]
		* [[Airman|AMN]]
		|label3 = Services
		|list3 =
		* [[Andorian Imperial Guard ranks|Andorian]]
		}}'''

	private PageApi pageApiMock

	private RanksTemplateService ranksTemplateService

	void setup() {
		pageApiMock = Mock()
		ranksTemplateService = new RanksTemplateService(pageApiMock, new WikitextApiImpl())
	}

	void "parses template wikitext, then tells which page titles were found and which were not"() {
		given:
		Page page = new Page(wikitext: TEMPLATE_TEXT)

		when:
		boolean isFleetRank = ranksTemplateService.isFleetRank('Crewman')

		then:
		1 * pageApiMock.getTemplate(TemplateTitle.RANKS, MediaWikiSource.MEMORY_ALPHA_EN) >> page
		0 * _

		then:
		0 * _
		isFleetRank
		ranksTemplateService.isMilitaryRank('Private')

		then:
		0 * _
		!ranksTemplateService.isFleetRank('airman')
		!ranksTemplateService.isMilitaryRank('Captain')
		!ranksTemplateService.isMilitaryRank('Andorian Imperial Guard ranks')
	}

	void "tells that there are no ranks when template has another format"() {
		when:
		boolean isFleetRank = ranksTemplateService.isFleetRank('Crewman')

		then:
		1 * pageApiMock.getTemplate(TemplateTitle.RANKS, MediaWikiSource.MEMORY_ALPHA_EN) >> new Page(wikitext: 'Fleet: [[Crewman|CRM]]')
		0 * _
		!isFleetRank
	}

}
