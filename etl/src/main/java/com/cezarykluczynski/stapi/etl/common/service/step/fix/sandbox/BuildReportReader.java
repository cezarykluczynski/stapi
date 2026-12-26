package com.cezarykluczynski.stapi.etl.common.service.step.fix.sandbox;

import com.cezarykluczynski.stapi.etl.common.service.step.fix.StepFixProperties;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads what Gradle writes only to reports: findings of CodeNarc and SpotBugs. It reads them in the sandbox, because code that ran there could
 * have replaced a report with a link to another file.
 */
@Service
@RequiredArgsConstructor
class BuildReportReader {

	private static final Pattern TAG = Pattern.compile("<[^>]*>");
	private static final Pattern SPOT_BUGS_FINDING = Pattern.compile("<BugInstance[^>]*type=\"([^\"]+)\".*?</BugInstance>", Pattern.DOTALL);
	private static final Pattern SOURCE_LINE = Pattern.compile("<SourceLine[^>]*>");

	private final StepFixProperties stepFixProperties;
	private final Sandbox sandbox;

	List<String> read(String module) {
		List<String> findings = new ArrayList<>();
		String codeNarcReport = readFile(module, "codenarc/test.html");
		String violations = StringUtils.substringBetween(codeNarcReport, "Source Line / Message", "Rule Descriptions");
		String text = violations == null ? "" : StringUtils.normalizeSpace(TAG.matcher(violations).replaceAll(" "));
		if (!text.isEmpty()) {
			findings.add("CodeNarc: " + text);
		}
		Matcher matcher = SPOT_BUGS_FINDING.matcher(readFile(module, "spotbugs/main/spotbugs.xml"));
		while (matcher.find()) {
			Matcher sourceLine = SOURCE_LINE.matcher(matcher.group());
			findings.add(String.format("SpotBugs: %s %s", matcher.group(1), sourceLine.find() ? sourceLine.group() : ""));
		}
		return findings;
	}

	private String readFile(String module, String report) {
		SandboxResult sandboxResult = sandbox.run(new SandboxCommand("report", SandboxBuild.CODE_DIRECTORY,
				List.of("cat", String.format("%s/build/reports/%s", module, report)), Map.of(), stepFixProperties.getBuildTimeout()));
		return sandboxResult.successful() ? String.join("\n", sandboxResult.output()) : "";
	}

}
