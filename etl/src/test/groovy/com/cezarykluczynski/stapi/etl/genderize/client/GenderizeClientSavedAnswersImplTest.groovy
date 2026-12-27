package com.cezarykluczynski.stapi.etl.genderize.client

import com.cezarykluczynski.stapi.etl.genderize.dto.NameGenderDTO
import spock.lang.Specification
import spock.lang.TempDir
import tools.jackson.databind.json.JsonMapper

import java.nio.file.Files
import java.nio.file.Path

class GenderizeClientSavedAnswersImplTest extends Specification {

	@TempDir
	Path directory

	void "knows saved answers only"() {
		given:
		Path file = directory.resolve('answers.json')
		Files.writeString(file, '{"Nichelle": {"name": "Nichelle", "gender": "female", "probability": 0.99}, '
				+ '"Xyz": {"name": "Xyz", "gender": null, "probability": 0.0}}')
		GenderizeClientSavedAnswersImpl genderizeClient = createClient(file)

		when:
		NameGenderDTO nameGenderDTO = genderizeClient.getNameGender('Nichelle')

		then:
		nameGenderDTO.name == 'Nichelle'
		nameGenderDTO.gender == 'female'
		nameGenderDTO.probability == 0.99F

		expect:
		genderizeClient.getNameGender('Xyz') == null
		genderizeClient.getNameGender('Unknown') == null
	}

	void "works without a file"() {
		expect:
		createClient(directory.resolve('missing.json')).getNameGender('Nichelle') == null
	}

	private static GenderizeClientSavedAnswersImpl createClient(Path file) {
		GenderizeClientSavedAnswersImpl genderizeClient = new GenderizeClientSavedAnswersImpl(file.toString(), JsonMapper.builder().build())
		genderizeClient.afterPropertiesSet()
		genderizeClient
	}

}
