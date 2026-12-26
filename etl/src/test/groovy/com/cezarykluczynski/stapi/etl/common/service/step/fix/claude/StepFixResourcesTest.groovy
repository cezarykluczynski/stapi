package com.cezarykluczynski.stapi.etl.common.service.step.fix.claude

import com.cezarykluczynski.stapi.etl.common.service.step.check.investigation.StepCheckResources
import com.cezarykluczynski.stapi.etl.common.service.step.fix.StepFixProperties
import spock.lang.Specification
import tools.jackson.databind.json.JsonMapper

class StepFixResourcesTest extends Specification {

	void "has the tools of the check, without its report, and its own ones"() {
		given:
		JsonMapper jsonMapper = JsonMapper.builder().build()

		when:
		StepFixResources stepFixResources = new StepFixResources(jsonMapper, new StepCheckResources(jsonMapper), new StepFixProperties(effort: 'low'))
		List<String> tools = stepFixResources.claudeInstructions.tools()*.path('name')*.asString()

		then:
		tools.size() == 15
		tools.containsAll(['read_code', 'read_wiki_page', 'edit_file', 'create_file', 'run_tests', 'run_static_checks', StepFixer.SUBMIT_FIX,
				StepFixer.REPORT_NO_FIX])
		!tools.contains('submit_report')
		stepFixResources.claudeInstructions.effort() == 'low'
		stepFixResources.claudeInstructions.systemPrompt().contains('first_step')
		stepFixResources.claudeInstructions.tools().each {
			assert it.path('input_schema').path('required').valueStream().allMatch { required ->
				it.path('input_schema').path('properties').has(required.asString()) }
		}
	}

}
