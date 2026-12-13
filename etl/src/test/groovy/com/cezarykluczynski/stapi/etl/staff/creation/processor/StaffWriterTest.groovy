package com.cezarykluczynski.stapi.etl.staff.creation.processor

import com.cezarykluczynski.stapi.model.page.entity.Page
import com.cezarykluczynski.stapi.model.staff.entity.Staff
import com.cezarykluczynski.stapi.model.staff.repository.StaffRepository
import com.google.common.collect.Lists
import org.springframework.batch.infrastructure.item.Chunk
import spock.lang.Specification

class StaffWriterTest extends Specification {

	private StaffRepository staffRepositoryMock

	private StaffWriter staffWriterMock

	void setup() {
		staffRepositoryMock = Mock()
		staffWriterMock = new StaffWriter(staffRepositoryMock)
	}

	void "saves every entity separately using repository"() {
		given:
		Staff staff1 = new Staff(name: 'Staff 1', page: new Page(pageId: 1L))
		Staff staff2 = new Staff(name: 'Staff 2', page: new Page(pageId: 2L))

		when:
		staffWriterMock.write(new Chunk(Lists.newArrayList(staff1, staff2)))

		then:
		1 * staffRepositoryMock.save(staff1)

		then:
		1 * staffRepositoryMock.save(staff2)
		0 * _
	}

	void "rethrows exception when entity cannot be saved, and does not save subsequent entities"() {
		given:
		Staff staff1 = new Staff(name: 'Staff 1', page: new Page(pageId: 1L))
		Staff staff2 = new Staff(name: 'Staff 2', page: new Page(pageId: 2L))
		RuntimeException exception = new RuntimeException('Cannot save')

		when:
		staffWriterMock.write(new Chunk(Lists.newArrayList(staff1, staff2)))

		then:
		1 * staffRepositoryMock.save(staff1) >> { throw exception }
		0 * _
		RuntimeException thrownException = thrown(RuntimeException)
		thrownException.is(exception)
	}

}
