package com.cezarykluczynski.stapi.etl.genderize.store;

import com.cezarykluczynski.stapi.etl.common.aws.S3ClientFactory;
import com.cezarykluczynski.stapi.etl.genderize.dto.NameGenderDTO;
import com.cezarykluczynski.stapi.util.constant.SpringProfile;
import com.google.common.collect.Maps;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.util.Map;
import java.util.SortedMap;

/**
 * Keeps answers from genderize.io in a single JSON object in S3, by name. The whole object is written after each new answer, which
 * is fine for the few hundred names a run asks for. The object is shared by all runs, so its key must not contain the run id. When
 * the saved answers cannot be read at startup, nothing is saved in this run, because that would replace them. Failures are logged,
 * and never stop the ETL.
 */
@Slf4j
@Service
@Profile(SpringProfile.GENDERIZE)
@RequiredArgsConstructor
@ConditionalOnProperty(value = "source.genderize.answers.s3.enabled", havingValue = "true")
public class S3GenderizeAnswersStore implements InitializingBean, DisposableBean {

	private static final TypeReference<Map<String, NameGenderDTO>> ANSWERS_TYPE = new TypeReference<>() {
	};

	private final GenderizeAnswersS3Properties genderizeAnswersS3Properties;

	private final S3ClientFactory s3ClientFactory;

	private final ObjectMapper objectMapper;

	// sorted, so that the object is easy to read
	private final SortedMap<String, NameGenderDTO> answers = Maps.newTreeMap();

	private S3Client s3Client;

	private boolean loaded;

	@Override
	public void afterPropertiesSet() {
		if (StringUtils.isAnyBlank(genderizeAnswersS3Properties.getBucket(), genderizeAnswersS3Properties.getKey())) {
			throw new IllegalStateException("Saved genderize.io answers need source.genderize.answers.s3.bucket and .key to be set.");
		}
		s3Client = s3ClientFactory.create("saved genderize.io answers in S3", genderizeAnswersS3Properties.getRegion(),
				genderizeAnswersS3Properties.getProfile());
		load();
	}

	@Override
	public void destroy() {
		if (s3Client != null) {
			s3Client.close();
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
			byte[] content = objectMapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(answers);
			s3Client.putObject(PutObjectRequest.builder()
					.bucket(genderizeAnswersS3Properties.getBucket())
					.key(genderizeAnswersS3Properties.getKey())
					.contentType("application/json")
					.build(), RequestBody.fromBytes(content));
		} catch (RuntimeException e) {
			// the next save writes all the answers again
			log.warn("Could not save genderize.io answer for name \"{}\" to S3.", name, e);
		}
	}

	private void load() {
		try {
			byte[] content = s3Client.getObjectAsBytes(GetObjectRequest.builder()
					.bucket(genderizeAnswersS3Properties.getBucket())
					.key(genderizeAnswersS3Properties.getKey())
					.build())
					.asByteArray();
			answers.putAll(objectMapper.readValue(content, ANSWERS_TYPE));
			loaded = true;
			log.info("Loaded {} saved genderize.io answers from S3.", answers.size());
		} catch (NoSuchKeyException e) {
			loaded = true;
			log.info("There are no saved genderize.io answers in S3 yet.");
		} catch (RuntimeException e) {
			log.error("Could not read saved genderize.io answers from S3. Names will be asked for again, and no answers saved in this run.", e);
		}
	}

}
