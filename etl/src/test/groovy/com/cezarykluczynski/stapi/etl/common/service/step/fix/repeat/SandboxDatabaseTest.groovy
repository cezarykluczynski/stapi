package com.cezarykluczynski.stapi.etl.common.service.step.fix.repeat

import com.cezarykluczynski.stapi.etl.common.service.step.check.StepCheckStore
import com.cezarykluczynski.stapi.etl.common.service.step.fix.StepFixProperties
import com.cezarykluczynski.stapi.etl.common.service.step.fix.sandbox.Sandbox
import com.cezarykluczynski.stapi.etl.common.service.step.fix.sandbox.SandboxCommand
import com.cezarykluczynski.stapi.etl.common.service.step.fix.sandbox.SandboxResult
import com.cezarykluczynski.stapi.etl.configuration.job.properties.StepProperties
import com.cezarykluczynski.stapi.etl.configuration.job.properties.StepToStepPropertiesProvider
import spock.lang.Specification
import spock.lang.TempDir

import java.nio.file.Files
import java.nio.file.Path

class SandboxDatabaseTest extends Specification {

	@TempDir
	Path directory

	StepCheckStore stepCheckStoreMock = Mock()
	StepToStepPropertiesProvider stepToStepPropertiesProviderMock = Mock()
	Sandbox sandboxMock = Mock()
	SandboxDatabase sandboxDatabase

	void setup() {
		StepFixProperties stepFixProperties = new StepFixProperties(directory: directory.toString(),
				database: new StepFixProperties.Database(name: 'fix', username: 'fixer', password: 'secret'))
		sandboxDatabase = new SandboxDatabase(stepFixProperties, stepCheckStoreMock, stepToStepPropertiesProviderMock, sandboxMock)
	}

	void "restores the checkpoint before the step, without its owners"() {
		given:
		SandboxCommand restore = null

		when:
		sandboxDatabase.restoreBefore(3)

		then:
		1 * stepToStepPropertiesProviderMock.provide() >> [CREATE_A: new StepProperties(order: 1), CREATE_B: new StepProperties(order: 2),
				CREATE_C: new StepProperties(order: 3)]
		1 * stepCheckStoreMock.find('step_02_CREATE_B.sql') >> Optional.of(('CREATE SCHEMA stapi;\nALTER SCHEMA stapi OWNER TO postgres;\n'
				+ 'ALTER TABLE stapi.a OWNER TO postgres;\nALTER TABLE ONLY stapi.a ADD PRIMARY KEY (id);\n').bytes)
		1 * sandboxMock.run(_ as SandboxCommand) >> { SandboxCommand command -> restore = command; new SandboxResult(0, []) }
		0 * _
		Files.readString(directory.resolve('checkpoint.sql')) ==
				'DROP SCHEMA IF EXISTS stapi CASCADE;\nCREATE SCHEMA stapi;\n\n\nALTER TABLE ONLY stapi.a ADD PRIMARY KEY (id);\n'
		restore.arguments().containsAll(['psql', '--username', 'fixer', '--dbname', 'fix'])
		restore.environment() == [PGPASSWORD: 'secret']
	}

	void "starts with an empty schema before the first step"() {
		when:
		sandboxDatabase.restoreBefore(1)

		then:
		1 * sandboxMock.run(_ as SandboxCommand) >> new SandboxResult(0, [])
		0 * _
		Files.readString(directory.resolve('checkpoint.sql')).endsWith('CREATE SCHEMA stapi;\n')
	}

	void "tells when there is no checkpoint, or it cannot be restored"() {
		when:
		sandboxDatabase.restoreBefore(2)

		then:
		1 * stepToStepPropertiesProviderMock.provide() >> [CREATE_A: new StepProperties(order: 1)]
		1 * stepCheckStoreMock.find('step_01_CREATE_A.sql') >> Optional.empty()
		0 * _
		thrown(IllegalArgumentException)

		when:
		sandboxDatabase.restoreBefore(1)

		then:
		1 * sandboxMock.run(_ as SandboxCommand) >> new SandboxResult(3, ['no connection'])
		0 * _
		IllegalStateException e = thrown()
		e.message.contains('no connection')
	}

}
