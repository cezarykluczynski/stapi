package com.cezarykluczynski.stapi.etl.common.service.step.fix.repeat

import com.cezarykluczynski.stapi.etl.common.service.step.fix.StepFixProperties
import com.cezarykluczynski.stapi.etl.common.service.step.fix.sandbox.Sandbox
import com.cezarykluczynski.stapi.etl.common.service.step.fix.sandbox.SandboxCommand
import com.cezarykluczynski.stapi.etl.common.service.step.fix.sandbox.SandboxResult
import spock.lang.Specification

import java.nio.file.Path

class SandboxSourceDataTest extends Specification {

	static final Path DIRECTORY = Path.of('fix', 'source-data').toAbsolutePath()

	StepFixProperties stepFixProperties = new StepFixProperties(directory: 'fix', sourceDataInS3: true)
	SourceDataDownloader sourceDataDownloaderMock = Mock()
	Sandbox sandboxMock = Mock()
	SandboxSourceData sandboxSourceData = new SandboxSourceData(stepFixProperties, sourceDataDownloaderMock, sandboxMock)

	void "downloads the data once, and copies it for each repeat"() {
		given:
		List<List<String>> commands = []

		when:
		sandboxSourceData.restore()
		sandboxSourceData.restore()

		then:
		1 * sourceDataDownloaderMock.download(DIRECTORY)
		4 * sandboxMock.run(_) >> { SandboxCommand sandboxCommand ->
			commands << sandboxCommand.arguments()
			new SandboxResult(0, [])
		}
		0 * _
		commands[0] == ['rm', '-rf', 'pages', 'genderize-answers.json']
		commands[1] == ['cp', '-r', DIRECTORY.resolve('pages').toString(), DIRECTORY.resolve('genderize-answers.json').toString(), '.']
		commands[2..3] == commands[0..1]
	}

	void "downloads again after a failed download"() {
		when:
		sandboxSourceData.restore()

		then:
		1 * sourceDataDownloaderMock.download(DIRECTORY) >> { throw new IllegalStateException() }
		0 * _
		thrown(IllegalStateException)

		when:
		sandboxSourceData.restore()

		then:
		1 * sourceDataDownloaderMock.download(DIRECTORY)
		2 * sandboxMock.run(_) >> new SandboxResult(0, [])
		0 * _
	}

	void "does not go on without the data"() {
		when:
		sandboxSourceData.restore()

		then:
		1 * sourceDataDownloaderMock.download(DIRECTORY)
		1 * sandboxMock.run(_) >> new SandboxResult(1, ['No space left on device'])
		0 * _
		IllegalStateException e = thrown()
		e.message.contains('No space left on device')
	}

	void "does nothing when the data is in the sandbox already"() {
		given:
		stepFixProperties.sourceDataInS3 = false

		when:
		sandboxSourceData.restore()

		then:
		0 * _
	}

}
