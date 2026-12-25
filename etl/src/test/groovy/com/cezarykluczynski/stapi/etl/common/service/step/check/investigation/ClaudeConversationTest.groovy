package com.cezarykluczynski.stapi.etl.common.service.step.check.investigation

import com.anthropic.client.AnthropicClient
import com.anthropic.core.ObjectMappers
import com.anthropic.models.beta.messages.BetaMessage
import com.anthropic.models.beta.messages.MessageCreateParams
import com.anthropic.services.blocking.BetaService
import com.anthropic.services.blocking.beta.MessageService
import com.cezarykluczynski.stapi.etl.common.service.step.check.StepCheckProperties
import spock.lang.Specification
import tools.jackson.databind.json.JsonMapper

class ClaudeConversationTest extends Specification {

	MessageService messageServiceMock = Mock()
	AnthropicClient anthropicClient = Stub {
		beta() >> Stub(BetaService) {
			messages() >> messageServiceMock
		}
	}
	ClaudeConversation claudeConversation = new ClaudeConversation(anthropicClient, new StepCheckProperties.Claude(), JsonMapper.builder().build(),
			MessageCreateParams.builder().model('claude-opus-5-6').maxTokens(100).addUserMessage('Hello').build())

	void "keeps the whole history, and counts the cost"() {
		given:
		MessageCreateParams secondRequest = null
		MessageCreateParams thirdRequest = null

		when:
		ClaudeReply claudeReply = claudeConversation.start()
		claudeConversation.answer([new ClaudeReply.ToolAnswer('t1', 'Not there', true)], 'Hurry')
		claudeConversation.say('Go on')

		then:
		1 * messageServiceMock.create { MessageCreateParams request -> request.messages().size() == 1 } >> message('tool_use',
				'''{"type": "thinking", "thinking": "", "signature": "abc"},
				{"type": "tool_use", "id": "t1", "name": "get_record", "input": {"uid": "M1", "offset": 2}}''')
		1 * messageServiceMock.create { MessageCreateParams request -> request.messages().size() == 3 } >> { MessageCreateParams request ->
			secondRequest = request
			message('end_turn', '{"type": "text", "text": "Done"}')
		}
		1 * messageServiceMock.create { MessageCreateParams request -> request.messages().size() == 5 } >> { MessageCreateParams request ->
			thirdRequest = request
			message('end_turn', '{"type": "text", "text": "Done"}')
		}
		0 * _
		claudeReply.stopReason() == 'tool_use'
		claudeReply.toolCalls()*.name() == ['get_record']
		claudeReply.toolCalls()[0].id() == 't1'
		claudeReply.toolCalls()[0].input().path('uid').asString() == 'M1'
		claudeReply.toolCalls()[0].input().path('offset').asInt() == 2
		Math.abs(claudeReply.cost() - (1000 * 4 + 100 * 20 + 2000 * 5 + 10000 * 0.2) / 1000000) < 0.000001
		secondRequest.messages()[1].content().get().asContentBlockParams()[0].thinking().get().signature() == 'abc'
		secondRequest.messages()[2].content().get().asContentBlockParams()[0].toolResult().get()._isError().asKnown().get()
		secondRequest.messages()[2].content().get().asContentBlockParams()[1].text().get().text() == 'Hurry'
		thirdRequest.messages()[4].content().get().asString() == 'Go on'
	}

	private static BetaMessage message(String stopReason, String content) {
		ObjectMappers.jsonMapper().readValue("""{"id": "m", "type": "message", "role": "assistant", "model": "claude-opus-5-6", "content": [$content],
				"stop_reason": "$stopReason", "usage": {"input_tokens": 1000, "output_tokens": 100, "cache_creation_input_tokens": 2000,
				"cache_read_input_tokens": 10000}}""", BetaMessage)
	}

}
