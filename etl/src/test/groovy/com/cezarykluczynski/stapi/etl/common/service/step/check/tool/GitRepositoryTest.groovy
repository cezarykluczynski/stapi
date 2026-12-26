package com.cezarykluczynski.stapi.etl.common.service.step.check.tool

import com.cezarykluczynski.stapi.etl.common.service.step.check.StepCheckProperties
import spock.lang.Specification
import spock.lang.TempDir

import java.nio.file.Files
import java.nio.file.Path
import java.time.LocalDate

class GitRepositoryTest extends Specification {

	@TempDir
	Path directory

	GitRepository gitRepository

	void setup() {
		gitRepository = new GitRepository(new StepCheckProperties(repositoryDirectory: directory.toString()), new GitCommandRunner())
		git('init', '--quiet')
		commit('First', 'one\ntwo\n')
		commit('Second', 'one\nthree\n')
		Files.writeString(directory.resolve('secret.properties'), 'three=secret')
	}

	void "searches committed files"() {
		expect:
		gitRepository.search('thr(e+)', '') == ['src/A.java:2:three']
		gitRepository.search('three', 'src') == ['src/A.java:2:three']
		gitRepository.search('two', '') == []
	}

	void "reads commit"() {
		expect:
		gitRepository.readCommit() ==~ /[0-9a-f]{7,}/
	}

	void "reads committed files"() {
		expect:
		gitRepository.readFile('src/A.java') == ['one', 'three']

		when:
		gitRepository.readFile('secret.properties')

		then:
		thrown(IllegalArgumentException)
	}

	void "reads history"() {
		when:
		List<String> commits = gitRepository.readHistory('', LocalDate.of(2020, 1, 1))
		List<String> changes = gitRepository.readHistory('src/A.java', LocalDate.of(2020, 1, 1))

		then:
		commits.size() == 2
		commits[0] ==~ /commit \w+ of [\d-]+: Second/
		changes.contains('-two')
		changes.contains('+three')
		gitRepository.readHistory('', LocalDate.of(2090, 1, 1)) == []
	}

	private void commit(String message, String content) {
		Files.createDirectories(directory.resolve('src'))
		Files.writeString(directory.resolve('src/A.java'), content)
		git('add', 'src')
		git('-c', 'user.name=Test', '-c', 'user.email=test@example.com', '-c', 'commit.gpgsign=false', 'commit', '--quiet', '-m', message)
	}

	private void git(String... arguments) {
		Process process = new ProcessBuilder(['git'] + arguments.toList()).directory(directory.toFile()).redirectErrorStream(true).start()
		assert process.waitFor() == 0 : process.inputStream.text
	}

}
