package com.cezarykluczynski.stapi.etl.genderize.store;

import com.cezarykluczynski.stapi.etl.common.checkpoint.CheckpointProperties;
import com.cezarykluczynski.stapi.etl.common.checkpoint.S3CheckpointStore;
import com.cezarykluczynski.stapi.etl.genderize.dto.NameGenderDTO;
import com.cezarykluczynski.stapi.util.constant.SpringProfile;
import com.google.common.collect.Maps;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.util.Map;
import java.util.Optional;
import java.util.SortedMap;

/**
 * Keeps answers from genderize.io that S3GenderizeAnswersStore does not, next to the checkpoints of the run. Steps that run again when the
 * run is resumed then do not use up the quota for the same names, while other runs still ask for them. Failures are logged, and never stop
 * the ETL.
 */
@Slf4j
@Service
@Profile(SpringProfile.GENDERIZE)
@RequiredArgsConstructor
@ConditionalOnProperty(value = "etl.checkpoint.s3.enabled", havingValue = "true")
public class RunGenderizeAnswersStore implements InitializingBean {

	private static final String FILE_NAME = "genderize-answers.json";
	private static final TypeReference<Map<String, NameGenderDTO>> ANSWERS_TYPE = new TypeReference<>() {
	};

	private final S3CheckpointStore s3CheckpointStore;
	private final CheckpointProperties checkpointProperties;
	private final ObjectMapper objectMapper;

	private final SortedMap<String, NameGenderDTO> answers = Maps.newTreeMap();
	private boolean loaded;

	@Override
	public void afterPropertiesSet() {
		try {
			Optional<byte[]> content = s3CheckpointStore.downloadFile(checkpointProperties.getRunId(), FILE_NAME);
			content.ifPresent(savedAnswers -> answers.putAll(objectMapper.readValue(savedAnswers, ANSWERS_TYPE)));
			loaded = true;
			log.info("Loaded {} genderize.io answers saved earlier in this run.", answers.size());
		} catch (RuntimeException e) {
			log.error("Could not read genderize.io answers of this run. Names will be asked for again, and no more answers saved.", e);
		}
	}

	public synchronized Map<String, NameGenderDTO> getAnswers() {
		return Map.copyOf(answers);
	}

	public synchronized void save(String name, NameGenderDTO nameGenderDTO) {
		answers.put(name, nameGenderDTO);
		if (!loaded) {
			return;
		}
		try {
			s3CheckpointStore.uploadFile(FILE_NAME, objectMapper.writeValueAsBytes(answers));
		} catch (RuntimeException e) {
			// the next save writes all the answers again
			log.warn("Could not save genderize.io answer for name \"{}\" of this run.", name, e);
		}
	}

}
