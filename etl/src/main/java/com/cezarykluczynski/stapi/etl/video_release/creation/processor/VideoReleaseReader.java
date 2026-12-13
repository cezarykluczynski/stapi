package com.cezarykluczynski.stapi.etl.video_release.creation.processor;

import com.cezarykluczynski.stapi.etl.mediawiki.dto.PageHeader;
import lombok.extern.slf4j.Slf4j;
import org.springframework.batch.infrastructure.item.support.ListItemReader;

import java.util.List;

@Slf4j
public class VideoReleaseReader extends ListItemReader<PageHeader> {

	public VideoReleaseReader(List<PageHeader> list) {
		super(list);
		log.info("Initial size of video releases list: {}", list.size());
	}

}
