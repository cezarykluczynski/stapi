package com.cezarykluczynski.stapi.server.staff.reader;

import com.cezarykluczynski.stapi.client.rest.model.StaffV3FullResponse;
import com.cezarykluczynski.stapi.model.staff.entity.Staff;
import com.cezarykluczynski.stapi.server.common.reader.FullReader;
import com.cezarykluczynski.stapi.server.common.validator.StaticValidator;
import com.cezarykluczynski.stapi.server.staff.dto.StaffV2RestBeanParams;
import com.cezarykluczynski.stapi.server.staff.mapper.StaffFullRestMapper;
import com.cezarykluczynski.stapi.server.staff.query.StaffRestQuery;
import com.google.common.collect.Iterables;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;

@Service
public class StaffV3RestReader implements FullReader<StaffV3FullResponse> {

	private final StaffRestQuery staffRestQuery;

	private final StaffFullRestMapper staffFullRestMapper;

	public StaffV3RestReader(StaffRestQuery staffRestQuery,
			StaffFullRestMapper staffFullRestMapper) {
		this.staffRestQuery = staffRestQuery;
		this.staffFullRestMapper = staffFullRestMapper;
	}

	@Override
	public StaffV3FullResponse readFull(String uid) {
		StaticValidator.requireUid(uid);
		StaffV2RestBeanParams staffV3RestBeanParams = new StaffV2RestBeanParams();
		staffV3RestBeanParams.setUid(uid);
		Page<Staff> staffPage = staffRestQuery.query(staffV3RestBeanParams);
		StaffV3FullResponse staffResponse = new StaffV3FullResponse();
		staffResponse.setStaff(staffFullRestMapper
				.mapV3Full(Iterables.getOnlyElement(staffPage.getContent(), null)));
		return staffResponse;
	}

}
