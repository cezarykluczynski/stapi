package com.cezarykluczynski.stapi.etl.common.service.step.fix.repeat;

import com.cezarykluczynski.stapi.etl.common.service.step.check.StepCheckProperties;
import com.cezarykluczynski.stapi.etl.common.service.step.check.snapshot.ApiConnector;
import com.cezarykluczynski.stapi.etl.common.service.step.check.snapshot.ApiSnapshotException;
import com.cezarykluczynski.stapi.etl.common.service.step.fix.StepFixProperties;
import com.cezarykluczynski.stapi.etl.common.service.step.fix.sandbox.Sandbox;
import com.cezarykluczynski.stapi.etl.common.service.step.fix.sandbox.SandboxCommand;
import com.cezarykluczynski.stapi.etl.common.service.step.fix.sandbox.SandboxResult;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * The application in the sandbox: runs steps, then serves their results until the next start.
 */
@Slf4j
@Service
@RequiredArgsConstructor
class SandboxApplication implements DisposableBean {

	private final StepFixProperties stepFixProperties;
	private final StepCheckProperties stepCheckProperties;
	private final Sandbox sandbox;
	private final ApiConnector apiConnector;

	private Process server;

	SandboxResult runSteps(String applicationFile, int stepCount) {
		stopServer();
		return sandbox.run(createCommand("etl", applicationFile, "--spring.batch.job.enabled=true", "--etl.headless.enabled=true",
				"--etl.headless.max-steps=" + stepCount));
	}

	void startServer(String applicationFile) {
		stopServer();
		server = sandbox.start(createCommand("server", applicationFile));
		Instant deadline = Instant.now().plus(stepFixProperties.getStartTimeout());
		String url = stepCheckProperties.getCurrentUrl() + "/api/v1/rest/common/dataVersion";
		while (server.isAlive() && Instant.now().isBefore(deadline)) {
			try {
				// tries a few times, with pauses
				apiConnector.get(url);
				return;
			} catch (ApiSnapshotException e) {
				log.info("The application in the sandbox does not answer yet.");
			}
		}
		throw new IllegalStateException("The application did not start; see the log of the server.");
	}

	void stopServer() {
		if (server != null) {
			sandbox.stop(server);
			server = null;
		}
	}

	@Override
	public void destroy() {
		stopServer();
	}

	private SandboxCommand createCommand(String name, String applicationFile, String... settings) {
		StepFixProperties.Database database = stepFixProperties.getDatabase();
		List<String> arguments = new ArrayList<>(List.of("java", "-Xmx" + stepFixProperties.getRepeatMemory(), "-jar", applicationFile,
				"--spring.profiles.active=default,repeat"));
		arguments.addAll(Arrays.asList(settings));
		return new SandboxCommand(name, "", arguments, Map.of(
				"STAPI_REPEAT_DATABASE_URL", String.format("jdbc:postgresql://%s:%d/%s", database.getHost(), database.getPort(), database.getName()),
				"STAPI_REPEAT_DATABASE_USERNAME", database.getUsername(),
				"STAPI_REPEAT_DATABASE_PASSWORD", database.getPassword()), stepFixProperties.getRepeatTimeout());
	}

}
