package com.cezarykluczynski.stapi.etl.genderize.client;

import com.cezarykluczynski.stapi.etl.genderize.dto.NameGenderDTO;
import com.cezarykluczynski.stapi.util.constant.SpringProfile;
import com.google.common.collect.Maps;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

/**
 * Knows only the answers of genderize.io that a run already got. For repeating a step of this run with the same data, without the API key.
 */
@Slf4j
@Service
@Profile(SpringProfile.REPEAT)
public class GenderizeClientSavedAnswersImpl implements GenderizeClient, InitializingBean {

	private static final TypeReference<Map<String, NameGenderDTO>> ANSWERS_TYPE = new TypeReference<>() {
	};

	private final Path file;

	private final ObjectMapper objectMapper;

	private final Map<String, NameGenderDTO> answers = Maps.newHashMap();

	@SuppressFBWarnings("EI_EXPOSE_REP2")
	public GenderizeClientSavedAnswersImpl(@Value("${source.genderize.answers.file}") String file, ObjectMapper objectMapper) {
		this.file = Path.of(file);
		this.objectMapper = objectMapper;
	}

	@Override
	public void afterPropertiesSet() {
		if (Files.exists(file)) {
			answers.putAll(objectMapper.readValue(file.toFile(), ANSWERS_TYPE));
		}
		log.info("Genders of {} names are known.", answers.size());
	}

	@Override
	public NameGenderDTO getNameGender(String name) {
		NameGenderDTO nameGenderDTO = answers.get(name);
		if (nameGenderDTO == null) {
			log.info("There is no saved answer of genderize.io for name \"{}\".", name);
			return null;
		}
		return nameGenderDTO.getGender() == null || nameGenderDTO.getProbability() == null ? null : nameGenderDTO;
	}

}
