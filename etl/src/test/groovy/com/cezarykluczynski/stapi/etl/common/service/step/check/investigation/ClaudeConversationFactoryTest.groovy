package com.cezarykluczynski.stapi.etl.common.service.step.check.investigation

import com.anthropic.models.beta.messages.BetaOutputConfig
import com.anthropic.models.beta.messages.MessageCreateParams
import com.cezarykluczynski.stapi.etl.common.service.step.check.StepCheckProperties
import spock.lang.Specification
import tools.jackson.databind.json.JsonMapper

class ClaudeConversationFactoryTest extends Specification {

	JsonMapper jsonMapper = JsonMapper.builder().build()
	StepCheckProperties stepCheckProperties = new StepCheckProperties()
	ClaudeConversationFactory claudeConversationFactory = new ClaudeConversationFactory(stepCheckProperties, new StepCheckResources(jsonMapper),
			jsonMapper)

	void "creates the first request"() {
		given:
		StepCheckResources stepCheckResources = new StepCheckResources(jsonMapper)
		ClaudeInstructions claudeInstructions = new ClaudeInstructions('System', stepCheckResources.tools.valueStream().toList(), 'high')

		when:
		MessageCreateParams request = claudeConversationFactory.createFirstRequest(claudeInstructions, 'Hello')

		then:
		request.model().toString() == 'claude-opus-5-6'
		request.maxTokens() == 20000
		request.outputConfig().get().effort().get() == BetaOutputConfig.Effort.HIGH
		request.system().get().asString() == 'System'
		request.cacheControl().present
		request.fallbacks().present
		request.messages().size() == 1
		request.tools().get().size() == 10
		request.tools().get().first().betaTool().get().name() == 'list_differences'
		request.tools().get().first().betaTool().get().inputSchema()._additionalProperties().keySet() == ['properties', 'required'] as Set
	}

	void "creates a conversation"() {
		given:
		stepCheckProperties.claude.apiKey = 'key'

		expect:
		claudeConversationFactory.create('Hello') != null
	}

	void "needs a key"() {
		when:
		claudeConversationFactory.create('Hello')

		then:
		thrown(IllegalStateException)
	}

}
