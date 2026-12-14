package com.cezarykluczynski.stapi.etl.mediawiki.util.constant;

import java.util.Optional;

public final class UserAgent {

	/**
	 * Sent with every request the ETL makes to external sources, so their operators can tell who is calling.
	 * The version comes from the etl jar's manifest; it is missing when running from classes, e.g. in tests.
	 */
	public static final String VALUE = String.format("STAPI-ETL/%s (https://stapi.co)",
			Optional.ofNullable(UserAgent.class.getPackage().getImplementationVersion()).orElse("dev"));

	private UserAgent() {
	}

}
