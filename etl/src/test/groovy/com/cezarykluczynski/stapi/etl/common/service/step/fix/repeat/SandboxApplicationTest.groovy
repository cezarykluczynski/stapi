package com.cezarykluczynski.stapi.etl.common.service.step.fix.repeat

import com.cezarykluczynski.stapi.etl.common.service.step.check.StepCheckProperties
import com.cezarykluczynski.stapi.etl.common.service.step.check.snapshot.ApiConnector
import com.cezarykluczynski.stapi.etl.common.service.step.check.snapshot.ApiSnapshotException
import com.cezarykluczynski.stapi.etl.common.service.step.fix.StepFixProperties
import com.cezarykluczynski.stapi.etl.common.service.step.fix.sandbox.Sandbox
import com.cezarykluczynski.stapi.etl.common.service.step.fix.sandbox.SandboxCommand
import com.cezarykluczynski.stapi.etl.common.service.step.fix.sandbox.SandboxResult
import spock.lang.Specification

import java.time.Duration

class SandboxApplicationTest extends Specification {

	static final String DATA_VERSION = 'http://localhost:8787/api/v1/rest/common/dataVersion'

	StepFixProperties stepFixProperties = new StepFixProperties(
			database: new StepFixProperties.Database(name: 'fix', username: 'fixer', password: 'secret'))
	Sandbox sandboxMock = Mock()
	ApiConnector apiConnectorMock = Mock()
	Process processMock = Mock()
	SandboxApplication sandboxApplication = new SandboxApplication(stepFixProperties,
			new StepCheckProperties(currentUrl: 'http://localhost:8787'), sandboxMock, apiConnectorMock)

	void "runs steps"() {
		given:
		SandboxResult sandboxResult = new SandboxResult(4, [])
		SandboxCommand etl = null

		when:
		SandboxResult result = sandboxApplication.runSteps('original.war', 2)

		then:
		1 * sandboxMock.run(_ as SandboxCommand) >> { SandboxCommand command -> etl = command; sandboxResult }
		0 * _
		result == sandboxResult
		etl.arguments().containsAll(['original.war', '--spring.profiles.active=default,repeat', '--etl.headless.enabled=true',
				'--etl.headless.max-steps=2'])
		etl.environment() == [STAPI_REPEAT_DATABASE_URL: 'jdbc:postgresql://127.0.0.1:5432/fix', STAPI_REPEAT_DATABASE_USERNAME: 'fixer',
				STAPI_REPEAT_DATABASE_PASSWORD: 'secret']
	}

	void "waits for the server, which runs until it is stopped"() {
		when:
		sandboxApplication.startServer('original.war')

		then:
		1 * sandboxMock.start { SandboxCommand it -> !it.arguments().contains('--etl.headless.enabled=true') } >> processMock
		2 * processMock.alive >> true
		2 * apiConnectorMock.get(DATA_VERSION) >> { throw new ApiSnapshotException('Not yet', null) } >> null
		0 * _

		when:
		sandboxApplication.destroy()
		sandboxApplication.destroy()

		then:
		1 * sandboxMock.stop(processMock)
		0 * _
	}

	void "tells when the server does not start"() {
		given:
		stepFixProperties.startTimeout = timeout

		when:
		sandboxApplication.startServer('original.war')

		then:
		1 * sandboxMock.start(_ as SandboxCommand) >> processMock
		1 * processMock.alive >> alive
		0 * _
		thrown(IllegalStateException)

		where:
		alive | timeout
		false | Duration.ofMinutes(1)
		true  | Duration.ZERO
	}

}
