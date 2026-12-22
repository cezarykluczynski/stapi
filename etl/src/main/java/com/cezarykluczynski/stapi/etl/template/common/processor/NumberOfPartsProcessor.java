package com.cezarykluczynski.stapi.etl.template.common.processor;

import com.google.common.primitives.Ints;
import org.apache.commons.lang3.StringUtils;
import org.springframework.batch.infrastructure.item.ItemProcessor;
import org.springframework.stereotype.Service;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class NumberOfPartsProcessor implements ItemProcessor<String, Integer> {

	private static final String PLUS_SIGN = "+";
	private static final Pattern PART_WITH_NUMBER = Pattern.compile("^\\s*(\\d+)\\D*$");

	@Override
	public Integer process(String item) throws Exception {
		if (item == null) {
			return null;
		}

		String valueToParse = item.endsWith(PLUS_SIGN) ? StringUtils.chop(item) : item;
		valueToParse = StringUtils.remove(valueToParse, ",");

		if (!valueToParse.contains(PLUS_SIGN)) {
			return Ints.tryParse(valueToParse);
		}

		// values like "32+2" or "22 + 2 specials" are regular issues and specials, all of them are counted
		int sum = 0;
		for (String part : StringUtils.splitPreserveAllTokens(valueToParse, PLUS_SIGN)) {
			Matcher matcher = PART_WITH_NUMBER.matcher(part);
			if (!matcher.matches()) {
				return null;
			}
			sum += Integer.parseInt(matcher.group(1));
		}
		return sum;
	}

}
