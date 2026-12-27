package com.cezarykluczynski.stapi.etl.common.service.step.fix;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.ExitCodeGenerator;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

/**
 * With etl.step-fix.enabled, headless mode does not run steps, but corrects the code after a check or a failed step that stopped the run. Then
 * the application exits.
 */
@Service
@RequiredArgsConstructor
@ConditionalOnProperty(value = "etl.step-fix.enabled", havingValue = "true")
public class StepFixRunner implements ApplicationRunner, ExitCodeGenerator {

	public static final int EXIT_CODE_FIXED = 0;
	/**
	 * Other than all exit codes of HeadlessEtlRunner.
	 */
	public static final int EXIT_CODE_NOT_FIXED = 7;

	private final StepFixExecutor stepFixExecutor;

	private int exitCode = EXIT_CODE_NOT_FIXED;

	@Override
	public void run(ApplicationArguments args) {
		exitCode = stepFixExecutor.execute() ? EXIT_CODE_FIXED : EXIT_CODE_NOT_FIXED;
	}

	@Override
	public int getExitCode() {
		return exitCode;
	}

}
