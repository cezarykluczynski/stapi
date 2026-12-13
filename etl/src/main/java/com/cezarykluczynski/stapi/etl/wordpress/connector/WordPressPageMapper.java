package com.cezarykluczynski.stapi.etl.wordpress.connector;

import com.cezarykluczynski.stapi.etl.wordpress.connector.dto.WordPressPageResponse;
import com.cezarykluczynski.stapi.etl.wordpress.connector.dto.WordPressRenderedText;
import com.cezarykluczynski.stapi.etl.wordpress.dto.Page;
import org.springframework.stereotype.Service;

@Service
public class WordPressPageMapper {

	public Page map(WordPressPageResponse input) {
		if (input == null) {
			return null;
		}

		Page page = new Page();
		page.setId(input.getId());
		page.setSlug(input.getSlug());

		WordPressRenderedText title = input.getTitle();

		if (title != null) {
			page.setRawTitle(title.getRaw());
			page.setRenderedTitle(title.getRendered());
		}

		WordPressRenderedText content = input.getContent();
		if (content != null) {
			page.setRawContent(content.getRaw());
			page.setRenderedContent(content.getRendered());
		}

		return page;
	}

}
