package com.cezarykluczynski.stapi.etl.common.service.step.fix;

import lombok.Data;
import lombok.ToString;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;
import java.util.List;
import java.util.Map;

@Data
@ConfigurationProperties(prefix = "etl.step-fix")
public class StepFixProperties {

	/**
	 * Instead of running the ETL, lets Claude correct the code after a check or a failed step that stopped the run, and proves the correction.
	 */
	private boolean enabled;

	/**
	 * Local clone of the STAPI repository from which the workspace of Claude is cloned.
	 */
	private String repository = ".";

	/**
	 * Revision that is corrected.
	 */
	private String revision = "HEAD";

	/**
	 * Directory for the sandbox and logs. The user of the sandbox needs to own the directory "sandbox" in it.
	 */
	private String directory;

	/**
	 * Put before every command that runs code written by Claude, to run it as a user without access to anything secret.
	 */
	private List<String> sandboxCommand = List.of();

	/**
	 * Environment of these commands; apart from it, they only get the PATH.
	 */
	private Map<String, String> sandboxEnvironment = Map.of();

	/**
	 * Whether steps are repeated with the wiki pages and genderize.io answers that the run has in S3. Otherwise they are expected in the sandbox.
	 */
	private boolean sourceDataInS3;

	private String psqlPath = "psql";

	/**
	 * Memory of the application that repeats the step.
	 */
	private String repeatMemory = "2g";

	private Duration buildTimeout = Duration.ofHours(1);

	private Duration repeatTimeout = Duration.ofHours(12);

	private Duration startTimeout = Duration.ofMinutes(10);

	/**
	 * How many times one step can be corrected in a run.
	 */
	private int maxFixes = 3;

	/**
	 * How many times Claude can submit a correction that turns out not to work.
	 */
	private int maxProofs = 3;

	private int maxRequests = 150;

	private String effort = "high";

	/**
	 * USD for one correction.
	 */
	private double maxCost = 10;

	/**
	 * USD for all corrections of one run.
	 */
	private double maxTotalCost = 50;

	private Database database = new Database();

	/**
	 * Database in which steps are repeated. The user owns it, and has no access to others.
	 */
	@Data
	public static class Database {

		private String host = "127.0.0.1";
		private int port = 5432;
		private String name;
		private String username;
		@ToString.Exclude
		private String password;

	}

}
