package com.cezarykluczynski.stapi.etl.mediawiki.api;

import com.cezarykluczynski.stapi.etl.mediawiki.api.enums.MediaWikiSource;
import com.cezarykluczynski.stapi.etl.mediawiki.connector.bliki.BlikiConnector;
import com.cezarykluczynski.stapi.etl.mediawiki.util.constant.ApiParams;
import com.google.common.collect.Maps;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Element;
import org.jsoup.parser.Parser;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.Optional;

/**
 * Lets MediaWiki expand wikitext with templates, parser functions and magic words (e.g. {{PAGESINCATEGORY:...}} or
 * {{#expr:...}}), which the parse tree leaves unexpanded. Results are kept for the run only: they can change without any
 * page being edited, e.g. when pages are added to a category, so they are never stored in the persistent page cache.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TemplateExpander {

	private final BlikiConnector blikiConnector;

	private final Map<String, Optional<String>> expanded = Maps.newConcurrentMap();

	public Optional<String> expand(String wikitext, MediaWikiSource mediaWikiSource) {
		return expanded.computeIfAbsent(mediaWikiSource + "|" + wikitext, key -> doExpand(wikitext, mediaWikiSource));
	}

	private Optional<String> doExpand(String wikitext, MediaWikiSource mediaWikiSource) {
		Map<String, String> params = Maps.newHashMap();
		params.put(ApiParams.KEY_ACTION, ApiParams.KEY_ACTION_VALUE_EXPANDTEMPLATES);
		params.put(ApiParams.KEY_TEXT, wikitext);
		params.put(ApiParams.KEY_PROP, ApiParams.KEY_PROP_VALUE_WIKITEXT);
		try {
			Element result = Jsoup.parse(blikiConnector.readXML(params, mediaWikiSource), "", Parser.xmlParser())
					.selectFirst("expandtemplates > wikitext");
			if (result == null) {
				log.warn("MediaWiki did not expand {} from {}.", wikitext, mediaWikiSource);
				return Optional.empty();
			}
			return Optional.of(result.text().trim());
		} catch (RuntimeException e) {
			log.warn("Could not expand {} from {}: {}", wikitext, mediaWikiSource, e.getMessage());
			return Optional.empty();
		}
	}

}
