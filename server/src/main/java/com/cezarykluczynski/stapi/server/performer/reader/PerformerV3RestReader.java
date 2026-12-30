package com.cezarykluczynski.stapi.server.performer.reader;

import com.cezarykluczynski.stapi.client.rest.model.PerformerV3FullResponse;
import com.cezarykluczynski.stapi.model.performer.entity.Performer;
import com.cezarykluczynski.stapi.server.common.reader.FullReader;
import com.cezarykluczynski.stapi.server.common.validator.StaticValidator;
import com.cezarykluczynski.stapi.server.performer.dto.PerformerV2RestBeanParams;
import com.cezarykluczynski.stapi.server.performer.mapper.PerformerFullRestMapper;
import com.cezarykluczynski.stapi.server.performer.query.PerformerRestQuery;
import com.google.common.collect.Iterables;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;

@Service
public class PerformerV3RestReader implements FullReader<PerformerV3FullResponse> {

	private final PerformerRestQuery performerRestQuery;

	private final PerformerFullRestMapper performerFullRestMapper;

	public PerformerV3RestReader(PerformerRestQuery performerRestQuery,
			PerformerFullRestMapper performerFullRestMapper) {
		this.performerRestQuery = performerRestQuery;
		this.performerFullRestMapper = performerFullRestMapper;
	}

	@Override
	public PerformerV3FullResponse readFull(String uid) {
		StaticValidator.requireUid(uid);
		PerformerV2RestBeanParams performerV3RestBeanParams = new PerformerV2RestBeanParams();
		performerV3RestBeanParams.setUid(uid);
		Page<Performer> performerPage = performerRestQuery.query(performerV3RestBeanParams);
		PerformerV3FullResponse performerResponse = new PerformerV3FullResponse();
		performerResponse.setPerformer(performerFullRestMapper
				.mapV3Full(Iterables.getOnlyElement(performerPage.getContent(), null)));
		return performerResponse;
	}

}
