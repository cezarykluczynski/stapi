package com.cezarykluczynski.stapi.etl.common.service.step.fix.sandbox

import com.cezarykluczynski.stapi.etl.common.service.step.fix.StepFixProperties
import com.cezarykluczynski.stapi.etl.common.service.step.fix.workspace.FixWorkspace
import spock.lang.Specification
import spock.lang.TempDir

import java.nio.file.Files
import java.nio.file.Path

class SandboxBuildTest extends Specification {

	@TempDir
	Path directory

	FixWorkspace fixWorkspaceMock = Mock()
	Sandbox sandboxMock = Mock()
	BuildReportReader buildReportReaderMock = Mock()
	SandboxBuild sandboxBuild

	void setup() {
		sandboxBuild = new SandboxBuild(new StepFixProperties(directory: directory.toString()), fixWorkspaceMock, sandboxMock, buildReportReaderMock)
		fixWorkspaceMock.directory >> Path.of('workspace')
		sandboxMock.directory >> Path.of('sandbox')
	}

	void "runs tests on a fresh copy of the code"() {
		given:
		SandboxCommand export = null
		SandboxCommand gradle = null

		when:
		BuildResult buildResult = sandboxBuild.test('etl', ['*ATest', '*BTest'])

		then:
		1 * sandboxMock.run { it.name() == 'export' } >> { SandboxCommand command -> export = command; new SandboxResult(0, []) }

		then:
		1 * sandboxMock.run { it.name() == 'gradle' } >> { SandboxCommand command -> gradle = command; new SandboxResult(0, ['BUILD SUCCESSFUL']) }
		export.arguments().containsAll(['checkout-index', '--all', '--force', '--prefix=sandbox/code/'])
		gradle.directory() == 'code'
		gradle.arguments() == ['./gradlew', '--no-daemon', '--console=plain', '--continue', '--init-script',
				directory.resolve('init.gradle').toAbsolutePath().toString(), ':etl:test', '--tests', '*ATest', '--tests', '*BTest']
		Files.readString(directory.resolve('init.gradle')).contains('exceptionFormat')
		buildResult == new BuildResult(true, '')
	}

	void "describes failures of static checks"() {
		when:
		BuildResult buildResult = sandboxBuild.runStaticChecks(['etl', 'util'])

		then:
		1 * sandboxMock.run { it.name() == 'export' } >> new SandboxResult(0, [])
		1 * sandboxMock.run { it.name() == 'gradle' && it.arguments().containsAll([':etl:checkstyleMain', ':etl:spotbugsMain', ':util:codenarcTest']) } >>
				new SandboxResult(1, ['> Task :etl:compileJava', '', '[ant:checkstyle] [ERROR] A.java:5: Too long', '    10:11:12.123 [main] INFO'])
		1 * buildReportReaderMock.read('etl') >> ['CodeNarc: LineLength']
		1 * buildReportReaderMock.read('util') >> []
		!buildResult.successful()
		buildResult.problems() == 'CodeNarc: LineLength\n[ant:checkstyle] [ERROR] A.java:5: Too long'
	}

	void "leaves out the beginning of a long output"() {
		when:
		BuildResult buildResult = sandboxBuild.test('etl', [])

		then:
		1 * sandboxMock.run { it.name() == 'export' } >> new SandboxResult(0, [])
		1 * sandboxMock.run { it.name() == 'gradle' } >> new SandboxResult(null, (1..200).collect { 'line ' + it })
		buildResult.problems().startsWith('Gradle did not finish in time.\n[50 lines left out]\nline 51\n')
		buildResult.problems().endsWith('line 200')
	}

	void "keeps the application under another name"() {
		when:
		BuildResult buildResult = sandboxBuild.buildApplication('original.war')

		then:
		1 * sandboxMock.run { it.name() == 'export' } >> new SandboxResult(0, [])
		1 * sandboxMock.run { it.name() == 'gradle' && it.arguments().containsAll([':server:bootWar', '-x', 'npmBuild']) } >> new SandboxResult(0, [])
		1 * sandboxMock.run { it.arguments() == ['cp', 'code/server/build/libs/stapi.war', 'original.war'] } >> new SandboxResult(0, [])
		buildResult.successful()
	}

	void "stops when the code cannot be copied"() {
		when:
		sandboxBuild.test('etl', [])

		then:
		1 * sandboxMock.run { it.name() == 'export' } >> new SandboxResult(1, ['disk full'])
		IllegalStateException e = thrown()
		e.message.contains('disk full')
	}

}
