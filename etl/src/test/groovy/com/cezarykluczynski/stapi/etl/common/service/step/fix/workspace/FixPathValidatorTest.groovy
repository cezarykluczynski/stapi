package com.cezarykluczynski.stapi.etl.common.service.step.fix.workspace

import spock.lang.Specification

class FixPathValidatorTest extends Specification {

	static final String ETL = 'etl/src/main/java/com/cezarykluczynski/stapi/etl/'

	FixPathValidator fixPathValidator = new FixPathValidator()

	void "accepts source files"() {
		when:
		fixPathValidator.validate(path)

		then:
		notThrown(IllegalArgumentException)

		where:
		path << [ETL + 'magazine/A.java', 'etl/src/test/groovy/com/ATest.groovy', 'etl/src/main/resources/trading_card/a.json',
				'model/src/main/java/com/A.java', 'model/src/test/groovy/ATest.groovy', 'util/src/main/java/A.java']
	}

	void "refuses everything else"() {
		when:
		fixPathValidator.validate(path)

		then:
		thrown(IllegalArgumentException)

		where:
		path << ['build.gradle', 'etl/build.gradle', '.github/workflows/ci.yml', 'docker/etl/run.sh', 'CLAUDE.md', 'terraform/etl.tf',
				'server/src/main/java/A.java', 'model/src/main/resources/liquibase/a.xml', 'client/src/main/resources/openapi/stapi.yaml',
				'etl/src/../build.json', 'etl/src/.git/a.json', '/etl/src/A.java', 'etl/src/a.sh', 'etl/src\\A.java', '', 'etl/src/A.java\n',
				ETL + 'common/service/step/check/StepCheckExecutor.java', ETL + 'common/service/step/fix/StepFixExecutor.java',
				'etl/src/main/resources/step-check/a.json', 'etl/src/main/resources/step-fix/tools.json',
				ETL + 'configuration/job/success/StepSuccessParametersProvider.java']
	}

}
