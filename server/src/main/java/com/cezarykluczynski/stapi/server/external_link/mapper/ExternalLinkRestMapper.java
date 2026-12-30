package com.cezarykluczynski.stapi.server.external_link.mapper;

import com.cezarykluczynski.stapi.model.external_link.entity.ExternalLink;
import com.cezarykluczynski.stapi.server.configuration.MapstructConfiguration;
import org.mapstruct.Mapper;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;

@Mapper(config = MapstructConfiguration.class)
public interface ExternalLinkRestMapper {

	com.cezarykluczynski.stapi.client.rest.model.ExternalLink map(ExternalLink externalLink);

	/**
	 * Sorts the links, because their order in the database is random.
	 */
	default List<com.cezarykluczynski.stapi.client.rest.model.ExternalLink> mapAll(Collection<ExternalLink> externalLinks) {
		return externalLinks.stream()
				.sorted(Comparator.comparing((ExternalLink externalLink) -> externalLink.getType().name()).thenComparing(ExternalLink::getLink))
				.map(this::map)
				.toList();
	}

}
