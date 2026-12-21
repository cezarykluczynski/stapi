package com.cezarykluczynski.stapi.etl.template.individual.processor;

import com.cezarykluczynski.stapi.etl.mediawiki.api.WikitextApi;
import com.cezarykluczynski.stapi.etl.mediawiki.api.dto.PageLink;
import com.cezarykluczynski.stapi.etl.template.common.processor.PageLinkToYearProcessor;
import com.cezarykluczynski.stapi.etl.template.common.processor.datetime.DayMonthPageLinkProcessor;
import com.cezarykluczynski.stapi.etl.template.individual.dto.DayMonthDTO;
import com.cezarykluczynski.stapi.etl.template.individual.dto.IndividualLifeBoundaryDTO;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.tuple.Pair;
import org.springframework.batch.infrastructure.item.ItemProcessor;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
@Slf4j
public class IndividualLifeBoundaryProcessor implements ItemProcessor<String, IndividualLifeBoundaryDTO> {

	private static final String LINE_BREAK = "<br";
	private static final Pattern LINK_OR_TEMPLATE = Pattern.compile("\\[\\[[^]]*]]|\\{\\{[^}]*}}");
	// a year on its own, like in "2369,<br>[[Deep Space 9]]", but not a part of a stardate, nor a year BC
	private static final Pattern YEAR = Pattern.compile("(?<![\\d.,])(\\d{4})(?!\\d|[.,]\\d|\\s*BC)");

	private final WikitextApi wikitextApi;

	private final PageLinkToYearProcessor pageLinkToYearProcessor;

	private final DayMonthPageLinkProcessor dayMonthPageLinkProcessor;

	private final DayInMonthProximityFindingProcessor dayInMonthProximityFindingProcessor;

	public IndividualLifeBoundaryProcessor(WikitextApi wikitextApi, PageLinkToYearProcessor pageLinkToYearProcessor,
			DayMonthPageLinkProcessor dayMonthPageLinkProcessor, DayInMonthProximityFindingProcessor dayInMonthProximityFindingProcessor) {
		this.wikitextApi = wikitextApi;
		this.pageLinkToYearProcessor = pageLinkToYearProcessor;
		this.dayMonthPageLinkProcessor = dayMonthPageLinkProcessor;
		this.dayInMonthProximityFindingProcessor = dayInMonthProximityFindingProcessor;
	}

	@Override
	@NonNull
	public IndividualLifeBoundaryDTO process(String item) throws Exception {
		IndividualLifeBoundaryDTO individualLifeBoundaryDTO = new IndividualLifeBoundaryDTO();
		List<PageLink> pageLinks = wikitextApi.getPageLinksFromWikitext(item);

		for (PageLink pageLink : pageLinks) {
			Integer yearFromProcessor = pageLinkToYearProcessor.process(pageLink);
			Integer currentYear = individualLifeBoundaryDTO.getYear();

			if (yearFromProcessor != null) {
				if (currentYear == null || currentYear.equals(yearFromProcessor)) {
					individualLifeBoundaryDTO.setYear(yearFromProcessor);
				} else {
					log.warn("Trying to set life boundary year value to \"{}\", but value \"{}\" already present, original value: \"{}\"",
							yearFromProcessor, currentYear, item);
				}
			} else {
				DayMonthDTO dayMonthDTO = dayMonthPageLinkProcessor.process(pageLink);
				if (individualLifeBoundaryDTO.getDay() == null) {
					individualLifeBoundaryDTO.setDay(dayMonthDTO.getDay());
				}

				if (individualLifeBoundaryDTO.getMonth() == null && dayMonthDTO.getMonth() != null) {
					individualLifeBoundaryDTO.setMonth(dayMonthDTO.getMonth().getValue());
				}

				if (individualLifeBoundaryDTO.getMonth() != null && individualLifeBoundaryDTO.getDay() == null) {
					individualLifeBoundaryDTO.setDay(dayInMonthProximityFindingProcessor.process(Pair.of(item, pageLink)));
				}
			}
		}

		if (individualLifeBoundaryDTO.getYear() == null && item != null) {
			individualLifeBoundaryDTO.setYear(findYearWithoutLink(item));
		}

		return individualLifeBoundaryDTO;
	}

	private static Integer findYearWithoutLink(String item) {
		String firstLine = LINK_OR_TEMPLATE.matcher(StringUtils.substringBefore(item, LINE_BREAK)).replaceAll(StringUtils.EMPTY);
		Matcher matcher = YEAR.matcher(firstLine);
		return matcher.find() ? Integer.valueOf(matcher.group(1)) : null;
	}

}
