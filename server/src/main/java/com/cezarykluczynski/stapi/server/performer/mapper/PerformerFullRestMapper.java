package com.cezarykluczynski.stapi.server.performer.mapper;

import com.cezarykluczynski.stapi.client.rest.model.PerformerFull;
import com.cezarykluczynski.stapi.client.rest.model.PerformerV2Full;
import com.cezarykluczynski.stapi.client.rest.model.PerformerV3Full;
import com.cezarykluczynski.stapi.model.performer.entity.Performer;
import com.cezarykluczynski.stapi.server.character.mapper.CharacterBaseRestMapper;
import com.cezarykluczynski.stapi.server.common.mapper.DateMapper;
import com.cezarykluczynski.stapi.server.common.mapper.EnumMapper;
import com.cezarykluczynski.stapi.server.configuration.MapstructConfiguration;
import com.cezarykluczynski.stapi.server.episode.mapper.EpisodeBaseRestMapper;
import com.cezarykluczynski.stapi.server.external_link.mapper.ExternalLinkRestMapper;
import com.cezarykluczynski.stapi.server.movie.mapper.MovieBaseRestMapper;
import org.mapstruct.Mapper;

@Mapper(config = MapstructConfiguration.class, uses = {CharacterBaseRestMapper.class, DateMapper.class, EnumMapper.class, EpisodeBaseRestMapper.class,
		ExternalLinkRestMapper.class, MovieBaseRestMapper.class})
public interface PerformerFullRestMapper {

	PerformerFull mapFull(Performer performer);

	PerformerV2Full mapV2Full(Performer performer);

	PerformerV3Full mapV3Full(Performer performer);

}
