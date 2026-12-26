package com.cezarykluczynski.stapi.etl.common.service.step.fix.sandbox

import com.cezarykluczynski.stapi.etl.common.service.step.fix.StepFixProperties
import spock.lang.Specification
import spock.lang.TempDir

import java.nio.file.Files
import java.nio.file.Path
import java.time.Duration

class SandboxTest extends Specification {

	@TempDir
	Path directory

	StepFixProperties stepFixProperties
	Sandbox sandbox

	void setup() {
		Files.createDirectories(directory.resolve('sandbox/code'))
		stepFixProperties = new StepFixProperties(directory: directory.toString(), sandboxEnvironment: [SANDBOX_HOME: 'nowhere'])
		sandbox = new Sandbox(stepFixProperties)
	}

	void "runs commands with their own environment only"() {
		when: 'git runs a shell command'
		SandboxResult sandboxResult = sandbox.run(command(['git', '-c', 'alias.variables=!env', 'variables'], 60))

		then:
		sandboxResult.successful()
		sandboxResult.output().contains('SANDBOX_HOME=nowhere')
		sandboxResult.output().contains('GIVEN=yes')
		sandboxResult.output().every { !it.startsWith('USERNAME=') && !it.startsWith('USER=') && !it.startsWith('JAVA_HOME=') }
		Files.exists(directory.resolve('logs/name.log'))
	}

	void "puts the command of the sandbox first"() {
		given:
		stepFixProperties.sandboxCommand = ['git', '-c', 'alias.first=!echo first']

		expect:
		sandbox.run(command(['first', 'second'], 60)).output() == ['first second']
	}

	void "tells failures and commands that take too long"() {
		when:
		SandboxResult failed = sandbox.run(command(['git', 'no-such-command'], 60))
		SandboxResult late = sandbox.run(command(['git', '-c', 'alias.wait=!sleep 30', 'wait'], 1))

		then:
		failed.exitCode() == 1
		!failed.successful()
		late.exitCode() == null
		!late.successful()
	}

	void "does not show the environment"() {
		expect:
		command(['git'], 1).toString() == 'name: git'
	}

	private static SandboxCommand command(List<String> arguments, int seconds) {
		new SandboxCommand('name', 'code', arguments, [GIVEN: 'yes'], Duration.ofSeconds(seconds))
	}

}
