package com.cezarykluczynski.stapi.server.book_collection.reader

import com.cezarykluczynski.stapi.client.rest.model.BookCollectionBase
import com.cezarykluczynski.stapi.client.rest.model.BookCollectionBaseResponse
import com.cezarykluczynski.stapi.client.rest.model.BookCollectionFull
import com.cezarykluczynski.stapi.client.rest.model.BookCollectionFullResponse
import com.cezarykluczynski.stapi.client.rest.model.ResponsePage
import com.cezarykluczynski.stapi.client.rest.model.ResponseSort
import com.cezarykluczynski.stapi.model.book_collection.entity.BookCollection
import com.cezarykluczynski.stapi.server.book_collection.dto.BookCollectionRestBeanParams
import com.cezarykluczynski.stapi.server.book_collection.mapper.BookCollectionBaseRestMapper
import com.cezarykluczynski.stapi.server.book_collection.mapper.BookCollectionFullRestMapper
import com.cezarykluczynski.stapi.server.book_collection.query.BookCollectionRestQuery
import com.cezarykluczynski.stapi.server.common.mapper.PageMapper
import com.cezarykluczynski.stapi.server.common.mapper.SortMapper
import com.cezarykluczynski.stapi.server.common.validator.exceptions.MissingUIDException
import com.cezarykluczynski.stapi.server.common.validator.exceptions.UidNotFoundException
import com.google.common.collect.Lists
import org.springframework.data.domain.Page
import spock.lang.Specification

class BookCollectionRestReaderTest extends Specification {

	private static final String UID = 'UID'
	private static final String SORT = 'SORT'

	private BookCollectionRestQuery bookCollectionRestQueryBuilderMock

	private BookCollectionBaseRestMapper bookCollectionBaseRestMapperMock

	private BookCollectionFullRestMapper bookCollectionFullRestMapperMock

	private PageMapper pageMapperMock

	private SortMapper sortMapperMock

	private BookCollectionRestReader bookCollectionRestReader

	void setup() {
		bookCollectionRestQueryBuilderMock = Mock()
		bookCollectionBaseRestMapperMock = Mock()
		bookCollectionFullRestMapperMock = Mock()
		pageMapperMock = Mock()
		sortMapperMock = Mock()
		bookCollectionRestReader = new BookCollectionRestReader(bookCollectionRestQueryBuilderMock, bookCollectionBaseRestMapperMock,
				bookCollectionFullRestMapperMock, pageMapperMock, sortMapperMock)
	}

	void "passed request to queryBuilder, then to mapper, and returns result"() {
		given:
		BookCollectionBase bookCollectionBase = Mock()
		BookCollection bookCollection = Mock()
		BookCollectionRestBeanParams bookCollectionRestBeanParams = Mock()
		List<BookCollectionBase> restBookCollectionList = Lists.newArrayList(bookCollectionBase)
		List<BookCollection> bookCollectionList = Lists.newArrayList(bookCollection)
		Page<BookCollection> bookCollectionPage = Mock()
		ResponsePage responsePage = Mock()
		ResponseSort responseSort = Mock()

		when:
		BookCollectionBaseResponse bookCollectionResponseOutput = bookCollectionRestReader.readBase(bookCollectionRestBeanParams)

		then:
		1 * bookCollectionRestQueryBuilderMock.query(bookCollectionRestBeanParams) >> bookCollectionPage
		1 * pageMapperMock.fromPageToRestResponsePage(bookCollectionPage) >> responsePage
		1 * bookCollectionRestBeanParams.sort >> SORT
		1 * sortMapperMock.map(SORT) >> responseSort
		1 * bookCollectionPage.content >> bookCollectionList
		1 * bookCollectionBaseRestMapperMock.mapBase(bookCollectionList) >> restBookCollectionList
		0 * _
		bookCollectionResponseOutput.bookCollections == restBookCollectionList
		bookCollectionResponseOutput.page == responsePage
		bookCollectionResponseOutput.sort == responseSort
	}

	void "passed UID to queryBuilder, then to mapper, and returns result"() {
		given:
		BookCollectionFull bookCollectionFull = Mock()
		BookCollection bookCollection = Mock()
		List<BookCollection> bookCollectionList = Lists.newArrayList(bookCollection)
		Page<BookCollection> bookCollectionPage = Mock()

		when:
		BookCollectionFullResponse bookCollectionResponseOutput = bookCollectionRestReader.readFull(UID)

		then:
		1 * bookCollectionRestQueryBuilderMock.query(_ as BookCollectionRestBeanParams) >> {
				BookCollectionRestBeanParams bookCollectionRestBeanParams ->
			assert bookCollectionRestBeanParams.uid == UID
			bookCollectionPage
		}
		1 * bookCollectionPage.content >> bookCollectionList
		1 * bookCollectionFullRestMapperMock.mapFull(bookCollection) >> bookCollectionFull
		0 * _
		bookCollectionResponseOutput.bookCollection == bookCollectionFull
	}

	void "throws exception when there is no entity with the given UID"() {
		given:
		Page<BookCollection> bookCollectionPage = Mock()

		when:
		bookCollectionRestReader.readFull(UID)

		then:
		1 * bookCollectionRestQueryBuilderMock.query(_ as BookCollectionRestBeanParams) >> bookCollectionPage
		1 * bookCollectionPage.content >> []
		0 * _
		thrown(UidNotFoundException)
	}

	void "requires UID in full request"() {
		when:
		bookCollectionRestReader.readFull(null)

		then:
		thrown(MissingUIDException)
	}

}
