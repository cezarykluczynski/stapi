package com.cezarykluczynski.stapi.etl.common.service.step.check.tool

import spock.lang.Specification
import spock.lang.TempDir

import java.nio.file.Path

class GitCommandRunnerTest extends Specification {

	@TempDir
	Path directory

	GitCommandRunner gitCommandRunner = new GitCommandRunner()

	void "returns output"() {
		expect:
		gitCommandRunner.run(directory, 0, ['--version']).startsWith('git version')
	}

	void "exit codes up to the highest one are not failures"() {
		when:
		String output = gitCommandRunner.run(directory, 128, ['log'])

		then:
		output.contains('not a git repository')

		when:
		gitCommandRunner.run(directory, 127, ['log'])

		then:
		IllegalArgumentException e = thrown()
		e.message.contains('not a git repository')
	}

}
