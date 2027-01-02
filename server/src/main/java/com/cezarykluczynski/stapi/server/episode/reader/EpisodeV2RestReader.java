package com.cezarykluczynski.stapi.server.episode.reader;

import com.cezarykluczynski.stapi.client.rest.model.EpisodeV2FullResponse;
import com.cezarykluczynski.stapi.model.episode.entity.Episode;
import com.cezarykluczynski.stapi.server.common.reader.FullReader;
import com.cezarykluczynski.stapi.server.common.validator.StaticValidator;
import com.cezarykluczynski.stapi.server.episode.dto.EpisodeRestBeanParams;
import com.cezarykluczynski.stapi.server.episode.mapper.EpisodeFullRestMapper;
import com.cezarykluczynski.stapi.server.episode.query.EpisodeRestQuery;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;

@Service
public class EpisodeV2RestReader implements FullReader<EpisodeV2FullResponse> {

	private final EpisodeRestQuery episodeRestQuery;

	private final EpisodeFullRestMapper episodeFullRestMapper;

	public EpisodeV2RestReader(EpisodeRestQuery episodeRestQuery,
			EpisodeFullRestMapper episodeFullRestMapper) {
		this.episodeRestQuery = episodeRestQuery;
		this.episodeFullRestMapper = episodeFullRestMapper;
	}

	@Override
	public EpisodeV2FullResponse readFull(String uid) {
		StaticValidator.requireUid(uid);
		EpisodeRestBeanParams episodeRestBeanParams = new EpisodeRestBeanParams();
		episodeRestBeanParams.setUid(uid);
		Page<Episode> episodePage = episodeRestQuery.query(episodeRestBeanParams);
		EpisodeV2FullResponse episodeResponse = new EpisodeV2FullResponse();
		episodeResponse.setEpisode(episodeFullRestMapper
				.mapV2Full(StaticValidator.requireFound(episodePage.getContent())));
		return episodeResponse;
	}

}
