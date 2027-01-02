package com.cezarykluczynski.stapi.server.movie.mapper;

import com.cezarykluczynski.stapi.client.rest.model.MovieFull;
import com.cezarykluczynski.stapi.client.rest.model.MovieV2Full;
import com.cezarykluczynski.stapi.model.movie.entity.Movie;
import com.cezarykluczynski.stapi.server.character.mapper.CharacterBaseRestMapper;
import com.cezarykluczynski.stapi.server.common.mapper.DateMapper;
import com.cezarykluczynski.stapi.server.common.mapper.EnumMapper;
import com.cezarykluczynski.stapi.server.configuration.MapstructConfiguration;
import com.cezarykluczynski.stapi.server.external_link.mapper.ExternalLinkRestMapper;
import com.cezarykluczynski.stapi.server.performer.mapper.PerformerBaseRestMapper;
import com.cezarykluczynski.stapi.server.staff.mapper.StaffBaseRestMapper;
import org.mapstruct.Mapper;

@Mapper(config = MapstructConfiguration.class, uses = {CharacterBaseRestMapper.class, DateMapper.class, EnumMapper.class,
		ExternalLinkRestMapper.class, PerformerBaseRestMapper.class, StaffBaseRestMapper.class})
public interface MovieFullRestMapper {

	MovieFull mapFull(Movie movieList);

	MovieV2Full mapV2Full(Movie movie);

}
