package com.cezarykluczynski.stapi.etl.template.spacecraft.processor;

import com.cezarykluczynski.stapi.etl.mediawiki.api.WikitextApi;
import com.cezarykluczynski.stapi.etl.template.util.PatternDictionary;
import com.google.common.collect.Lists;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.RegExUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.batch.infrastructure.item.ItemProcessor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.regex.Pattern;

@Service
@Slf4j
public class SpacecraftRegistryProcessor implements ItemProcessor<String, String> {

	private static final Pattern FOOTNOTE_LINK = Pattern.compile("↓");
	private static final Pattern HTML_TAG = Pattern.compile("</?[a-z]+>");
	// used on the wiki only for the looks, titles of the same shuttlecrafts have an ordinary slash
	private static final Pattern FRACTION_SLASH = Pattern.compile("\\s*⁄\\s*");

	private final WikitextApi wikitextApi;

	public SpacecraftRegistryProcessor(WikitextApi wikitextApi) {
		this.wikitextApi = wikitextApi;
	}

	@Override
	public String process(String item) throws Exception {
		if (StringUtils.isBlank(item)) {
			return null;
		}

		String wikitextWithoutLinks = wikitextApi.getWikitextWithoutLinks(item);
		List<String> wikitextWithoutLinksParts = Lists.newArrayList(wikitextWithoutLinks.split(PatternDictionary.BR));
		String registry = RegExUtils.replaceAll(wikitextWithoutLinksParts.get(0), FOOTNOTE_LINK, StringUtils.EMPTY);
		registry = RegExUtils.replaceAll(registry, HTML_TAG, StringUtils.EMPTY);
		return StringUtils.trimToNull(RegExUtils.replaceAll(registry, FRACTION_SLASH, "/"));
	}

}
