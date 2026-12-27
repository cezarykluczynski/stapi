package com.cezarykluczynski.stapi.etl.common.service.step.fix.repeat;

import com.cezarykluczynski.stapi.etl.common.service.step.fix.StepFixProperties;
import com.cezarykluczynski.stapi.etl.common.service.step.fix.sandbox.Sandbox;
import com.cezarykluczynski.stapi.etl.common.service.step.fix.sandbox.SandboxCommand;
import com.cezarykluczynski.stapi.etl.common.service.step.fix.sandbox.SandboxResult;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;

/**
 * Wiki pages and genderize.io answers in the sandbox. Each repeat starts with the same ones, so that only the code makes a difference.
 */
@Service
@RequiredArgsConstructor
class SandboxSourceData {

	private static final String NAME = "source-data";

	private final StepFixProperties stepFixProperties;
	private final SourceDataDownloader sourceDataDownloader;
	private final Sandbox sandbox;

	private boolean downloaded;

	void restore() {
		if (!stepFixProperties.isSourceDataInS3()) {
			return;
		}
		// outside of the sandbox, whose user could change it
		Path directory = Path.of(stepFixProperties.getDirectory(), NAME).toAbsolutePath();
		if (!downloaded) {
			sourceDataDownloader.download(directory);
			downloaded = true;
		}
		run("rm", "-rf", SourceDataDownloader.PAGES, SourceDataDownloader.ANSWERS);
		run("cp", "-r", directory.resolve(SourceDataDownloader.PAGES).toString(), directory.resolve(SourceDataDownloader.ANSWERS).toString(), ".");
	}

	private void run(String... arguments) {
		SandboxResult sandboxResult = sandbox.run(new SandboxCommand(NAME, "", List.of(arguments), Map.of(),
				stepFixProperties.getBuildTimeout()));
		if (!sandboxResult.successful()) {
			throw new IllegalStateException("The source data could not be copied: " + String.join(" ", sandboxResult.output()));
		}
	}

}
