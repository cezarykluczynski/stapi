package com.cezarykluczynski.stapi.etl.common.service.step.fix.sandbox;

import java.util.List;

/**
 * @param exitCode null when the command did not finish in time
 */
public record SandboxResult(Integer exitCode, List<String> output) {

	public SandboxResult {
		output = List.copyOf(output);
	}

	public boolean successful() {
		return exitCode != null && exitCode == 0;
	}

}
