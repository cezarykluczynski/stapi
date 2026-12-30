package com.cezarykluczynski.stapi.client.rest

import com.cezarykluczynski.stapi.client.rest.model.PerformerV2FullResponse
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import spock.lang.Specification

/**
 * Fields can be added to the API later, and they must not break clients that are already in use.
 */
class UnknownFieldsTest extends Specification {

	private static final String MODEL_DIRECTORY = 'com/cezarykluczynski/stapi/client/rest/model'

	void "reads response with unknown fields"() {
		when:
		PerformerV2FullResponse response = PerformerV2FullResponse.fromJson('''{
			"newObject": {"a": 1},
			"performer": {
				"uid": "UID",
				"name": "NAME",
				"newField": "value",
				"newList": [1, 2],
				"moviesPerformances": [{"uid": "MOVIE_UID", "title": "TITLE", "newField": null}]
			}
		}''')

		then:
		response.performer.uid == 'UID'
		response.performer.name == 'NAME'
		response.performer.moviesPerformances*.title == ['TITLE']
	}

	void "still requires fields that are always present"() {
		when:
		PerformerV2FullResponse.fromJson('{"performer": {"uid": "UID"}}')

		then:
		IllegalArgumentException exception = thrown()
		exception.message.contains('required field `name`')
	}

	void "no model class rejects unknown fields"() {
		given:
		JsonObject json = JsonParser.parseString('{"unknownField": 1}').asJsonObject
		List<Class> modelClasses = findModelClasses()

		when:
		List<String> strictClasses = modelClasses.findAll { rejectsAsUnknown(it, json) }*.simpleName

		then:
		modelClasses.size() > 300
		strictClasses == []
	}

	private static List<Class> findModelClasses() {
		URL directory = UnknownFieldsTest.classLoader.getResource(MODEL_DIRECTORY)
		new File(directory.toURI()).list()
				.findAll { it.endsWith('.class') && !it.contains('$') }
				.collect { UnknownFieldsTest.classLoader.loadClass("${MODEL_DIRECTORY.replace('/', '.')}.${it - '.class'}") }
				.findAll { it.declaredFields*.name.contains('openapiFields') }
	}

	private static boolean rejectsAsUnknown(Class modelClass, JsonElement json) {
		try {
			modelClass.validateJsonElement(json)
			false
		} catch (IllegalArgumentException e) {
			// a missing required field is another problem
			e.message.contains('unknownField') && !e.message.contains('required field')
		}
	}

}
