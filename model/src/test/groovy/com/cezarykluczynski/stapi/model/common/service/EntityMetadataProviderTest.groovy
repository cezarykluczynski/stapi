package com.cezarykluczynski.stapi.model.common.service

import com.cezarykluczynski.stapi.model.character.entity.Character
import com.cezarykluczynski.stapi.model.comic_series.entity.ComicSeries
import com.cezarykluczynski.stapi.model.series.entity.Series
import com.cezarykluczynski.stapi.util.exception.StapiRuntimeException
import com.google.common.collect.Maps
import com.google.common.collect.Sets
import jakarta.persistence.EntityManager
import jakarta.persistence.metamodel.EntityType
import jakarta.persistence.metamodel.Metamodel
import org.hibernate.Session
import org.hibernate.SessionFactory
import org.hibernate.engine.spi.SessionFactoryImplementor
import org.hibernate.metamodel.spi.MappingMetamodelImplementor
import org.hibernate.persister.entity.EntityPersister
import spock.lang.Specification

class EntityMetadataProviderTest extends Specification {

	private Metamodel metamodel

	private MappingMetamodelImplementor mappingMetamodel

	private Set<EntityType> entities

	private EntityManager entityManagerMock

	private EntityMetadataProvider entityMetadataProvider

	private Map<String, EntityPersister> classNameToMetadataMap

	void setup() {
		classNameToMetadataMap = Maps.newHashMap()

		metamodel = Mock()
		mappingMetamodel = Mock()

		entities = Sets.newHashSet()

		EntityType characterEntityType = Mock()
		characterEntityType.javaType >> Character
		EntityPersister characterClassMetadata = Mock()
		characterClassMetadata.mappedClass >> Character
		classNameToMetadataMap.put('com.cezarykluczynski.stapi.model.character.entity.Character', characterClassMetadata)
		mappingMetamodel.getEntityDescriptor('com.cezarykluczynski.stapi.model.character.entity.Character') >> characterClassMetadata

		EntityType seriesEntityType = Mock()
		seriesEntityType.javaType >> Series
		EntityPersister seriesClassMetadata = Mock()
		seriesClassMetadata.mappedClass >> Series
		classNameToMetadataMap.put('com.cezarykluczynski.stapi.model.series.entity.Series', seriesClassMetadata)
		mappingMetamodel.getEntityDescriptor('com.cezarykluczynski.stapi.model.series.entity.Series') >> seriesClassMetadata

		EntityType comicSeriesEntityType = Mock()
		comicSeriesEntityType.javaType >> ComicSeries
		EntityPersister comicSeriesClassMetadata = Mock()
		comicSeriesClassMetadata.mappedClass >> ComicSeries
		classNameToMetadataMap.put('com.cezarykluczynski.stapi.model.comic_series.entity.ComicSeries', comicSeriesClassMetadata)
		mappingMetamodel.getEntityDescriptor('com.cezarykluczynski.stapi.model.comic_series.entity.ComicSeries') >> comicSeriesClassMetadata

		entities.addAll(Sets.newHashSet(characterEntityType, seriesEntityType, comicSeriesEntityType))
		metamodel.entities >> entities

		SessionFactory sessionFactoryMock = Mock()

		Session session = Mock()
		session.sessionFactory >> sessionFactoryMock

		sessionFactoryMock.metamodel >> metamodel
		SessionFactoryImplementor sessionFactoryImplementorMock = Mock()
		sessionFactoryImplementorMock.mappingMetamodel >> mappingMetamodel
		sessionFactoryMock.unwrap(SessionFactoryImplementor) >> sessionFactoryImplementorMock

		entityManagerMock = Mock()
		entityManagerMock.delegate >> session
	}

	void "throws exception when entities can no longer be mapped to unique symbols"() {
		given:
		EntityType charSequenceEntityType = Mock()
		charSequenceEntityType.javaType >> CharSequence
		EntityPersister charSequenceClassMetadata = Mock()
		charSequenceClassMetadata.mappedClass >> CharSequence
		entities.add(charSequenceEntityType)
		mappingMetamodel.getEntityDescriptor('java.lang.CharSequence') >> charSequenceClassMetadata

		when:
		entityMetadataProvider = new EntityMetadataProvider(entityManagerMock)

		then:
		StapiRuntimeException stapiRuntimeException = thrown(StapiRuntimeException)
		stapiRuntimeException.message == 'Entity class collection no longer suitable for symbol generation. ' +
				'Trying to put symbol CH, but symbol already present.'
	}

	void "provides class name to symbol map"() {
		when:
		entityMetadataProvider = new EntityMetadataProvider(entityManagerMock)
		Map<String, String> classNameToSymbolMap = entityMetadataProvider.provideClassNameToSymbolMap()

		then:
		classNameToSymbolMap['com.cezarykluczynski.stapi.model.series.entity.Series'] == 'SE'
		classNameToSymbolMap['com.cezarykluczynski.stapi.model.character.entity.Character'] == 'CH'
		classNameToSymbolMap['com.cezarykluczynski.stapi.model.comic_series.entity.ComicSeries'] == 'CS'
	}

	void "provides class name to metadata map"() {
		when:
		entityMetadataProvider = new EntityMetadataProvider(entityManagerMock)
		Map<String, EntityPersister> classNameToMetadataMapOutput = entityMetadataProvider.provideClassNameToMetadataMap()

		then:
		classNameToMetadataMapOutput == classNameToMetadataMap
	}

	void "provides class simple name to class map"() {
		when:
		entityMetadataProvider = new EntityMetadataProvider(entityManagerMock)
		Map<String, Class> classSimpleNameToClassMap = entityMetadataProvider.provideClassSimpleNameToClassMap()

		then:
		classSimpleNameToClassMap['Series'] == Series
		classSimpleNameToClassMap['Character'] == Character
		classSimpleNameToClassMap['ComicSeries'] == ComicSeries
	}

}
