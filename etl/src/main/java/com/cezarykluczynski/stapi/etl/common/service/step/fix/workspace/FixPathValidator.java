package com.cezarykluczynski.stapi.etl.common.service.step.fix.workspace;

import org.springframework.stereotype.Service;

import java.util.List;
import java.util.regex.Pattern;

/**
 * Decides which files Claude can change. Everything that builds, checks, deploys or configures STAPI is left to the maintainer.
 * docker/fix/publish.sh checks the same rules again.
 */
@Service
public class FixPathValidator {

	private static final Pattern PATH = Pattern.compile("[A-Za-z0-9_-]+(/[A-Za-z0-9_-]+)*\\.(java|groovy|json|txt|xml|html)");
	private static final List<String> ALLOWED = List.of("etl/src/", "model/src/main/java/", "model/src/test/", "util/src/");
	private static final Pattern FORBIDDEN = Pattern.compile("/step/(check|fix)/|/step-(check|fix)/|/StepSuccessParametersProvider");

	public void validate(String path) {
		if (!PATH.matcher(path).matches() || ALLOWED.stream().noneMatch(path::startsWith) || FORBIDDEN.matcher(path).find()) {
			throw new IllegalArgumentException(String.format("%s cannot be changed. Allowed are source files in %s, except the checks of steps and "
					+ "the limits of the validation.", path, String.join(", ", ALLOWED)));
		}
	}

}
