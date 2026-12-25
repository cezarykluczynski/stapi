package com.cezarykluczynski.stapi.etl.common.service.step.check;

import lombok.Data;
import lombok.ToString;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Data
@ConfigurationProperties(prefix = "etl.step-check")
public class StepCheckProperties {

	/**
	 * How many records are read from one API at once. More than 10 made stapi.co slower.
	 */
	private int parallelRequests = 10;

	/**
	 * API with the previous release.
	 */
	private String releaseUrl = "https://stapi.co";

	/**
	 * API of this application, with the data of the current run.
	 */
	private String currentUrl = "http://localhost:8686";

	/**
	 * Clone of the STAPI repository from which this application was built, with its history.
	 */
	private String repositoryDirectory = ".";

	/**
	 * Requests to the wikis that one check may make.
	 */
	private int maxWikiRequests = 40;

	private Database database = new Database();

	private Claude claude = new Claude();

	/**
	 * Connection to the database of the current run, with a user that can only read schema stapi.
	 */
	@Data
	public static class Database {

		private String url;

		private String username;

		@ToString.Exclude
		private String password;

	}

	/**
	 * Prices are in USD for a million tokens.
	 */
	@Data
	public static class Claude {

		@ToString.Exclude
		private String apiKey;

		private String model = "claude-opus-5-6";

		private String effort = "medium";

		private int maxTokens = 20000;

		private int maxRequests = 60;

		/**
		 * USD for the check of one step.
		 */
		private double maxCost = 3;

		private double inputPrice = 4;

		private double outputPrice = 20;

		private double cacheWritePrice = 5;

		private double cacheReadPrice = 0.2;

	}

}
