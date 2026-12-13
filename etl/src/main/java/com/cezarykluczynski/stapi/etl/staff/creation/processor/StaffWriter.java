package com.cezarykluczynski.stapi.etl.staff.creation.processor;

import com.cezarykluczynski.stapi.model.staff.entity.Staff;
import com.cezarykluczynski.stapi.model.staff.repository.StaffRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.batch.infrastructure.item.Chunk;
import org.springframework.batch.infrastructure.item.ItemWriter;
import org.springframework.stereotype.Service;

@Slf4j
@Service
public class StaffWriter implements ItemWriter<Staff> {

	private final StaffRepository staffRepository;

	public StaffWriter(StaffRepository staffRepository) {
		this.staffRepository = staffRepository;
	}

	@Override
	public void write(Chunk<? extends Staff> items) throws Exception {
		for (Staff item : items) {
			try {
				staffRepository.save(item);
			} catch (Exception e) {
				log.info("Error saving staff {}.", item.getName(), e);
				throw e;
			}
		}
	}

}
