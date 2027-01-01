package com.cezarykluczynski.stapi.server.common.reader

import com.cezarykluczynski.stapi.model.book.entity.Book
import com.cezarykluczynski.stapi.model.character.entity.Character
import com.cezarykluczynski.stapi.model.common.annotation.enums.TrackedEntityType
import com.cezarykluczynski.stapi.model.common.service.EntityMetadataProvider
import com.cezarykluczynski.stapi.model.performer.entity.Performer
import com.cezarykluczynski.stapi.model.reference.entity.Reference
import com.cezarykluczynski.stapi.server.common.dto.RestEndpointDetailsDTO
import com.google.common.collect.Maps
import org.hibernate.persister.entity.EntityPersister
import spock.lang.Specification

class CommonEntitiesDetailsReaderTest extends Specification {

	private EntityMetadataProvider entityMetadataProviderMock

	private CommonEntitiesDetailsReader commonEntitiesDetailsReader

	private EntityPersister referenceClassMetadata

	private EntityPersister characterClassMetadata

	private EntityPersister bookClassMetadata

	private EntityPersister performerClassMetadata

	private Map<String, EntityPersister> classMetadataMap

	private Map<String, String> classNameToSymbolMap

	void setup() {
		classMetadataMap = Maps.newLinkedHashMap()
		referenceClassMetadata = Mock()
		characterClassMetadata = Mock()
		bookClassMetadata = Mock()
		performerClassMetadata = Mock()
		classMetadataMap.put('com.cezarykluczynski.stapi.model.reference.entity.Reference', referenceClassMetadata)
		classMetadataMap.put('com.cezarykluczynski.stapi.model.character.entity.Character', characterClassMetadata)
		classMetadataMap.put('com.cezarykluczynski.stapi.model.book.entity.Book', bookClassMetadata)
		classMetadataMap.put('com.cezarykluczynski.stapi.model.performer.entity.Performer', performerClassMetadata)

		classNameToSymbolMap = Maps.newHashMap()
		classNameToSymbolMap.put('com.cezarykluczynski.stapi.model.character.entity.Character', 'CH')
		classNameToSymbolMap.put('com.cezarykluczynski.stapi.model.book.entity.Book', 'BO')
		classNameToSymbolMap.put('com.cezarykluczynski.stapi.model.performer.entity.Performer', 'PE')

		entityMetadataProviderMock = Mock()
		commonEntitiesDetailsReader = new CommonEntitiesDetailsReader(entityMetadataProviderMock)
	}

	void "maps entities metadata to RestEndpointDetailsDTO"() {
		when:
		RestEndpointDetailsDTO restEndpointDetailsDTO = commonEntitiesDetailsReader.details()

		then:
		1 * entityMetadataProviderMock.provideClassNameToMetadataMap() >> classMetadataMap
		1 * entityMetadataProviderMock.provideClassNameToSymbolMap() >> classNameToSymbolMap
		1 * referenceClassMetadata.mappedClass >> Reference
		1 * characterClassMetadata.mappedClass >> Character
		1 * bookClassMetadata.mappedClass >> Book
		1 * performerClassMetadata.mappedClass >> Performer
		0 * _
		restEndpointDetailsDTO.details.size() == 3
		restEndpointDetailsDTO.details[0].name == 'Character'
		restEndpointDetailsDTO.details[0].type == TrackedEntityType.FICTIONAL_PRIMARY
		restEndpointDetailsDTO.details[0].apiEndpointSuffix == 'character'
		restEndpointDetailsDTO.details[0].symbol == 'CH'
		restEndpointDetailsDTO.details[0].singularName == 'character'
		restEndpointDetailsDTO.details[0].pluralName == 'characters'
		restEndpointDetailsDTO.details[0].version == 'v1'
		restEndpointDetailsDTO.details[0].fullVersion == 'v1'
		restEndpointDetailsDTO.details[1].name == 'Book'
		restEndpointDetailsDTO.details[1].type == TrackedEntityType.REAL_WORLD_PRIMARY
		restEndpointDetailsDTO.details[1].apiEndpointSuffix == 'book'
		restEndpointDetailsDTO.details[1].symbol == 'BO'
		restEndpointDetailsDTO.details[1].singularName == 'book'
		restEndpointDetailsDTO.details[1].pluralName == 'books'
		restEndpointDetailsDTO.details[1].version == 'v2'
		restEndpointDetailsDTO.details[1].fullVersion == 'v2'
		restEndpointDetailsDTO.details[2].name == 'Performer'
		restEndpointDetailsDTO.details[2].type == TrackedEntityType.REAL_WORLD_PRIMARY
		restEndpointDetailsDTO.details[2].apiEndpointSuffix == 'performer'
		restEndpointDetailsDTO.details[2].symbol == 'PE'
		restEndpointDetailsDTO.details[2].singularName == 'performer'
		restEndpointDetailsDTO.details[2].pluralName == 'performers'
		restEndpointDetailsDTO.details[2].version == 'v2'
		restEndpointDetailsDTO.details[2].fullVersion == 'v3'
	}

}
