package com.cezarykluczynski.stapi.server.external_link.mapper

import com.cezarykluczynski.stapi.client.rest.model.ExternalLink as RestExternalLink
import com.cezarykluczynski.stapi.model.external_link.entity.ExternalLink
import com.cezarykluczynski.stapi.model.external_link.entity.enums.ExternalLinkType
import com.cezarykluczynski.stapi.model.external_link.entity.enums.ExternalLinkTypeVariant
import org.mapstruct.factory.Mappers
import spock.lang.Specification

class ExternalLinkRestMapperTest extends Specification {

	private static final String RESOURCE_ID = 'RESOURCE_ID'
	private static final String LINK = 'LINK'

	private ExternalLinkRestMapper externalLinkRestMapper

	void setup() {
		externalLinkRestMapper = Mappers.getMapper(ExternalLinkRestMapper)
	}

	void "maps DB entity to REST entity"() {
		when:
		RestExternalLink externalLink = externalLinkRestMapper.map(new ExternalLink(
				type: ExternalLinkType.IMDB,
				variant: ExternalLinkTypeVariant.IMDB_NAME,
				resourceId: RESOURCE_ID,
				link: LINK))

		then:
		externalLink.type == 'IMDB'
		externalLink.variant == 'IMDB_NAME'
		externalLink.resourceId == RESOURCE_ID
		externalLink.link == LINK
	}

	void "maps link without variant"() {
		expect:
		externalLinkRestMapper.map(new ExternalLink(type: ExternalLinkType.TWITTER, link: LINK)).variant == null
	}

	void "sorts links by type, then by address"() {
		given:
		Set<ExternalLink> externalLinks = [
				new ExternalLink(type: ExternalLinkType.WIKIPEDIA, link: 'a'),
				new ExternalLink(type: ExternalLinkType.IMDB, link: 'c'),
				new ExternalLink(type: ExternalLinkType.IMDB, link: 'b')
		]

		expect:
		externalLinkRestMapper.mapAll(externalLinks)*.link == ['b', 'c', 'a']
	}

}
