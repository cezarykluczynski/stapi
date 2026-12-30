package com.cezarykluczynski.stapi.etl.template.common.factory

import com.cezarykluczynski.stapi.etl.common.dto.FixedValueHolder
import com.cezarykluczynski.stapi.model.common.service.UidGenerator
import com.cezarykluczynski.stapi.model.external_link.entity.ExternalLink
import com.cezarykluczynski.stapi.model.external_link.entity.enums.ExternalLinkType
import com.cezarykluczynski.stapi.model.external_link.entity.enums.ExternalLinkTypeVariant
import spock.lang.Specification

class ExternalLinkFactoryTest extends Specification {

	private static final String RESOURCE_ID = 'RESOURCE_ID'
	private static final String UID = 'UID'

	private UidGenerator uidGeneratorMock
	private ExternalLinkResourceIdFixedValueProvider externalLinkResourceIdFixedValueProviderMock
	private ExternalLinkFactory externalLinkFactory

	void setup() {
		uidGeneratorMock = Mock()
		externalLinkResourceIdFixedValueProviderMock = Mock()
		externalLinkFactory = new ExternalLinkFactory(uidGeneratorMock, externalLinkResourceIdFixedValueProviderMock)
	}

	void "creates link with type and no type variant"() {
		when:
		ExternalLink externalLink = externalLinkFactory.ofTypeVariantAndResourceId(ExternalLinkType.FACEBOOK, null, RESOURCE_ID)

		then:
		1 * externalLinkResourceIdFixedValueProviderMock.getSearchedValue(RESOURCE_ID) >> FixedValueHolder.notFound()
		1 * uidGeneratorMock.generateForExternalLink("https://www.facebook.com/$RESOURCE_ID") >> UID
		0 * _
		externalLink.type == ExternalLinkType.FACEBOOK
		externalLink.variant == null
		externalLink.resourceId == RESOURCE_ID
		externalLink.link == "https://www.facebook.com/$RESOURCE_ID"
		externalLink.uid == UID
	}

	void "creates external link without type, but with type variant"() {
		when:
		ExternalLink externalLink = externalLinkFactory
				.ofTypeVariantAndResourceId(null, ExternalLinkTypeVariant.YOUTUBE_USER, RESOURCE_ID)

		then:
		1 * externalLinkResourceIdFixedValueProviderMock.getSearchedValue(RESOURCE_ID) >> FixedValueHolder.notFound()
		1 * uidGeneratorMock.generateForExternalLink("https://www.youtube.com/user/$RESOURCE_ID") >> UID
		0 * _
		externalLink.type == ExternalLinkType.YOUTUBE
		externalLink.variant == ExternalLinkTypeVariant.YOUTUBE_USER
		externalLink.resourceId == RESOURCE_ID
		externalLink.link == "https://www.youtube.com/user/$RESOURCE_ID"
		externalLink.uid == UID
	}

	void "removes spaces around resource id"() {
		when:
		ExternalLink externalLink = externalLinkFactory
				.ofTypeVariantAndResourceId(ExternalLinkType.IMDB, ExternalLinkTypeVariant.IMDB_NAME, " $RESOURCE_ID ")

		then:
		1 * externalLinkResourceIdFixedValueProviderMock.getSearchedValue(RESOURCE_ID) >> FixedValueHolder.notFound()
		1 * uidGeneratorMock.generateForExternalLink("https://www.imdb.com/name/$RESOURCE_ID") >> UID
		0 * _
		externalLink.resourceId == RESOURCE_ID
		externalLink.link == "https://www.imdb.com/name/$RESOURCE_ID"
	}

	void "removes slash from the end of resource id"() {
		when:
		ExternalLink externalLink = externalLinkFactory
				.ofTypeVariantAndResourceId(ExternalLinkType.IMDB, ExternalLinkTypeVariant.IMDB_NAME, "$RESOURCE_ID/")

		then:
		1 * externalLinkResourceIdFixedValueProviderMock.getSearchedValue(RESOURCE_ID) >> FixedValueHolder.notFound()
		1 * uidGeneratorMock.generateForExternalLink("https://www.imdb.com/name/$RESOURCE_ID") >> UID
		0 * _
		externalLink.resourceId == RESOURCE_ID
		externalLink.link == "https://www.imdb.com/name/$RESOURCE_ID"
	}

	void "encodes characters that would break a link to a wiki page"() {
		when:
		ExternalLink externalLink = externalLinkFactory.ofTypeVariantAndResourceId(ExternalLinkType.MEMORY_ALPHA, null, 'Stacey "X" Smith?')

		then:
		1 * externalLinkResourceIdFixedValueProviderMock.getSearchedValue('Stacey "X" Smith?') >> FixedValueHolder.notFound()
		1 * uidGeneratorMock.generateForExternalLink('https://memory-alpha.fandom.com/wiki/Stacey_%22X%22_Smith%3F') >> UID
		0 * _
		externalLink.resourceId == 'Stacey_"X"_Smith?'
		externalLink.link == 'https://memory-alpha.fandom.com/wiki/Stacey_%22X%22_Smith%3F'
	}

	void "returns null when resource id is empty"() {
		when:
		ExternalLink externalLink = externalLinkFactory.ofTypeVariantAndResourceId(ExternalLinkType.FACEBOOK, null, resourceId)

		then:
		1 * externalLinkResourceIdFixedValueProviderMock.getSearchedValue(_) >> FixedValueHolder.notFound()
		0 * _
		externalLink == null

		where:
		resourceId << [null, '', ' ', '/']
	}

	void "uses fixed resource id, when there is one"() {
		when:
		ExternalLink externalLink = externalLinkFactory
				.ofTypeVariantAndResourceId(ExternalLinkType.IMDB, ExternalLinkTypeVariant.IMDB_NAME, 'WRONG_ID ')

		then:
		1 * externalLinkResourceIdFixedValueProviderMock.getSearchedValue('WRONG_ID') >> FixedValueHolder.found(RESOURCE_ID)
		1 * uidGeneratorMock.generateForExternalLink("https://www.imdb.com/name/$RESOURCE_ID") >> UID
		0 * _
		externalLink.resourceId == RESOURCE_ID
		externalLink.link == "https://www.imdb.com/name/$RESOURCE_ID"
	}

	void "throws exception when there is no type nor type variant"() {
		when:
		externalLinkFactory.ofTypeVariantAndResourceId(null, null, RESOURCE_ID)

		then:
		1 * externalLinkResourceIdFixedValueProviderMock.getSearchedValue(RESOURCE_ID) >> FixedValueHolder.notFound()
		0 * _
		thrown(RuntimeException)
	}

}
