package com.cezarykluczynski.stapi.etl.template.common.factory;

import com.cezarykluczynski.stapi.etl.common.dto.FixedValueHolder;
import com.cezarykluczynski.stapi.etl.common.interfaces.FixedValueProvider;
import com.google.common.collect.Maps;
import org.springframework.stereotype.Service;

import java.util.Map;

@Service
public class ExternalLinkResourceIdFixedValueProvider implements FixedValueProvider<String, String> {

	private static final Map<String, String> RESOURCE_ID_MAP = Maps.newHashMap();

	static {
		// Dan Jolley
		RESOURCE_ID_MAP.put("nm 6568673", "nm6568673");
		// Mario West
		RESOURCE_ID_MAP.put("scoutdonavan Scout Donavan", "scoutdonavan");
		// Greg Brodeur
		RESOURCE_ID_MAP.put("nmm3096312", "nm3096312");
		// Brent Spiner
		RESOURCE_ID_MAP.put("/brentspiner.html", "brentspiner.html");
		// Roxann Dawson
		RESOURCE_ID_MAP.put("/roxanndawson.html", "roxanndawson.html");
		// Mark Kosakura
		RESOURCE_ID_MAP.put("/KOSAKURA", "KOSAKURA");
		// Kairon John
		RESOURCE_ID_MAP.put("#!/KaironJohn", "KaironJohn");
		// Katie Cockrell
		RESOURCE_ID_MAP.put("#!/KatieCockrell", "KatieCockrell");
		// Tin Man (episode)
		RESOURCE_ID_MAP.put("/resources/scripts/168.txt", "resources/scripts/168.txt");
		RESOURCE_ID_MAP.put("@Jaysway_will", "Jaysway_will");
		RESOURCE_ID_MAP.put("atticuswebsite@", "atticuswebsite");
		RESOURCE_ID_MAP.put("tahirihvejdani@", "tahirihvejdani");
	}

	@Override
	public FixedValueHolder<String> getSearchedValue(String key) {
		return FixedValueHolder.of(RESOURCE_ID_MAP.containsKey(key), RESOURCE_ID_MAP.get(key));
	}

}
