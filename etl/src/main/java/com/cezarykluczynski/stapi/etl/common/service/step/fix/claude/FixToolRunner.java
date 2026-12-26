package com.cezarykluczynski.stapi.etl.common.service.step.fix.claude;

import com.cezarykluczynski.stapi.etl.common.service.step.check.investigation.ClaudeReply;
import com.cezarykluczynski.stapi.etl.common.service.step.check.investigation.StepInvestigation;
import com.cezarykluczynski.stapi.etl.common.service.step.check.tool.StepCheckToolRunner;
import com.cezarykluczynski.stapi.etl.common.service.step.check.tool.WikiRequestBudget;
import com.cezarykluczynski.stapi.etl.common.service.step.fix.sandbox.BuildResult;
import com.cezarykluczynski.stapi.etl.common.service.step.fix.sandbox.SandboxBuild;
import com.cezarykluczynski.stapi.etl.common.service.step.fix.workspace.FixWorkspace;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;

import java.util.List;
import java.util.Set;

/**
 * Runs the tools with which Claude changes and tests the code; the others are those of the check.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FixToolRunner {

	private static final String FILE = "file";
	private static final Set<String> MODULES = Set.of("etl", "model", "util");

	private final StepCheckToolRunner stepCheckToolRunner;
	private final FixWorkspace fixWorkspace;
	private final SandboxBuild sandboxBuild;

	public ClaudeReply.ToolAnswer run(ClaudeReply.ToolCall toolCall, StepInvestigation stepInvestigation, WikiRequestBudget wikiRequestBudget) {
		try {
			String answer = switch (toolCall.name()) {
				case "edit_file" -> edit(toolCall.input());
				case "create_file" -> create(toolCall.input());
				case "run_tests" -> test(toolCall.input());
				case "run_static_checks" -> describe(sandboxBuild.runStaticChecks(List.of(readModule(toolCall.input()))));
				default -> null;
			};
			return answer == null ? stepCheckToolRunner.run(toolCall, stepInvestigation, wikiRequestBudget)
					: new ClaudeReply.ToolAnswer(toolCall.id(), answer, false);
		} catch (RuntimeException e) {
			log.info("Tool {} failed.", toolCall.name(), e);
			return new ClaudeReply.ToolAnswer(toolCall.id(), String.valueOf(e.getMessage()), true);
		}
	}

	private String edit(JsonNode input) {
		fixWorkspace.edit(readText(input, FILE), readText(input, "old_text"), input.path("new_text").asString(""));
		return "Changed.";
	}

	private String create(JsonNode input) {
		fixWorkspace.write(readText(input, FILE), readText(input, "content"));
		return "Saved.";
	}

	private String test(JsonNode input) {
		List<String> tests = input.path("tests").valueStream().map(JsonNode::asString).toList();
		if (tests.isEmpty()) {
			throw new IllegalArgumentException("Name at least one test; all of them run when you submit the change.");
		}
		return describe(sandboxBuild.test(readModule(input), tests));
	}

	private static String describe(BuildResult buildResult) {
		return buildResult.successful() ? "Passed." : "Failed.\n" + buildResult.problems();
	}

	private static String readModule(JsonNode input) {
		String module = readText(input, "module");
		if (!MODULES.contains(module)) {
			throw new IllegalArgumentException(String.format("There is no module %s to change.", module));
		}
		return module;
	}

	private static String readText(JsonNode input, String field) {
		String text = input.path(field).asString("");
		if (text.isEmpty()) {
			throw new IllegalArgumentException(String.format("%s is missing.", field));
		}
		return text;
	}

}
