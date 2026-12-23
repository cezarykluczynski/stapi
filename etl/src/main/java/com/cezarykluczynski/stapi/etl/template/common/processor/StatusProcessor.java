package com.cezarykluczynski.stapi.etl.template.common.processor;

import com.cezarykluczynski.stapi.etl.mediawiki.api.WikitextApi;
import com.cezarykluczynski.stapi.etl.template.util.PatternDictionary;
import com.google.common.collect.Lists;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.RegExUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.batch.infrastructure.item.ItemProcessor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class StatusProcessor implements ItemProcessor<String, String> {

	private static final String PRESUM = "Presum";
	private static final String UNKNOWN = "Unknown";
	private static final String MUSEUM_SHIP = "Museum ship";
	private static final String DECOMMISSIONED = "Decommissioned";
	private static final String DESTROYED = "Destroyed";
	private static final String ED = "ed";
	private static final String SEPARATOR = "[,./]";

	private final WikitextApi wikitextApi;

	@Override
	@SuppressWarnings("ReturnCount")
	public String process(String item) throws Exception {
		if (StringUtils.isEmpty(item) || StringUtils.containsIgnoreCase(item, PRESUM) || StringUtils.startsWithIgnoreCase(item, UNKNOWN)) {
			return null;
		}
		final String wikitextWithoutLinks = wikitextApi.getWikitextWithoutLinks(item);

		String itemToProcess = Lists.newArrayList(wikitextWithoutLinks.split(PatternDictionary.BR)).get(0);

		if (itemToProcess.startsWith(MUSEUM_SHIP)) {
			return DECOMMISSIONED;
		}

		List<String> words = Lists.newArrayList(StringUtils.splitByWholeSeparator(itemToProcess, StringUtils.SPACE));

		if (words.size() == 1) {
			return capitalizeAndCleanFirst(words);
		}

		List<String> statusCandidates = getAdjectiveCandidates(words);

		if (statusCandidates.size() == 1) {
			return capitalizeAndCleanFirst(statusCandidates);
		}

		List<String> wordsWithoutTags = getWordsWithoutTags(words);

		if (wordsWithoutTags.size() == 1) {
			return capitalizeAndCleanFirst(wordsWithoutTags);
		}

		return getStatusWithoutDetails(item, itemToProcess);
	}

	// place or details after the status, like "Abandoned, Beta Quadrant" or "Crashed/Salvaged, Valeo Beta V"
	private String getStatusWithoutDetails(String item, String itemToProcess) {
		if (itemToProcess.startsWith(DESTROYED)) {
			return DESTROYED;
		}

		String beforeSeparator = itemToProcess.split(SEPARATOR, 2)[0].trim();
		if (!beforeSeparator.isEmpty() && !beforeSeparator.contains(StringUtils.SPACE)) {
			return capitalizeAndCleanFirst(Lists.newArrayList(beforeSeparator));
		}

		log.info("Could not map starship status candidate \"{}\" to starship status.", item);
		return null;
	}

	private List<String> getAdjectiveCandidates(List<String> words) {
		return words.stream()
				.filter(this::mightBeAdjective)
				.collect(Collectors.toList());
	}

	private List<String> getWordsWithoutTags(List<String> words) {
		List<String> wordsWithoutTags = Lists.newArrayList();

		for (String word : words) {
			if (StringUtils.containsAny(word, "[[", "(", "<")) {
				break;
			}

			wordsWithoutTags.add(word);
		}

		return wordsWithoutTags;
	}

	private String capitalizeAndCleanFirst(List<String> candidates) {
		return RegExUtils.removeAll(StringUtils.capitalize(candidates.get(0)), "'");
	}

	private boolean mightBeAdjective(String adjectiveCandidate) {
		return StringUtils.endsWith(adjectiveCandidate, ED);
	}

}
