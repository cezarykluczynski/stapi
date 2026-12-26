package com.cezarykluczynski.stapi.etl.genderize.client;

import com.cezarykluczynski.stapi.etl.genderize.dto.NameGenderDTO;
import com.cezarykluczynski.stapi.etl.genderize.store.RunGenderizeAnswersStore;
import com.cezarykluczynski.stapi.etl.genderize.store.S3GenderizeAnswersStore;
import com.cezarykluczynski.stapi.util.constant.SpringProfile;
import com.google.common.base.Preconditions;
import com.google.common.collect.Maps;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.math.NumberUtils;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.client.RestTemplate;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;

/**
 * Gets genders of first names from genderize.io. The quota counts names: it is small without an API key, and monthly with one
 * (source.genderize.apiKey, by default from the environment variable STAPI_GENDERIZE_API_KEY). Once it is used up, no calls are
 * made until it resets. Errors are logged, and never stop the ETL. When S3GenderizeAnswersStore is enabled, answers are kept between
 * runs, both those certain enough to be used, and those too uncertain to ever be. Names with answers in between are asked for again
 * in each run, because genderize.io can still become more certain about them, but only once, when RunGenderizeAnswersStore is enabled.
 */
@Service
@Slf4j
@Profile(SpringProfile.GENDERIZE)
public class GenderizeClientConnectableImpl implements GenderizeClient, InitializingBean {

	private static final long MINIMAL_INTERVAL = 1000L;
	private static final String LIMIT_HEADER = "X-Rate-Limit-Limit";
	private static final String RESET_HEADER = "X-Rate-Limit-Reset";
	private static final Duration DEFAULT_RESET = Duration.ofHours(1);

	private final Map<String, NameGenderDTO> nameGenderCache = Maps.newHashMap();

	private final String apiUrl;

	private final String apiKey;

	private final RestTemplate restTemplate;

	private final ObjectProvider<S3GenderizeAnswersStore> s3GenderizeAnswersStoreProvider;

	private final ObjectProvider<RunGenderizeAnswersStore> runGenderizeAnswersStoreProvider;

	private int callsCount;

	private long lastCallTime;

	private Instant limitedUntil = Instant.MIN;

	@SuppressFBWarnings("EI_EXPOSE_REP2")
	public GenderizeClientConnectableImpl(@Value("${source.genderize.apiUrl}") String apiUrl, @Value("${source.genderize.apiKey:}") String apiKey,
			RestTemplate restTemplate, ObjectProvider<S3GenderizeAnswersStore> s3GenderizeAnswersStoreProvider,
			ObjectProvider<RunGenderizeAnswersStore> runGenderizeAnswersStoreProvider) {
		Preconditions.checkNotNull(apiUrl);
		this.apiUrl = apiUrl;
		this.apiKey = apiKey;
		this.restTemplate = restTemplate;
		this.s3GenderizeAnswersStoreProvider = s3GenderizeAnswersStoreProvider;
		this.runGenderizeAnswersStoreProvider = runGenderizeAnswersStoreProvider;
	}

	@Override
	public void afterPropertiesSet() {
		runGenderizeAnswersStoreProvider.ifAvailable(runGenderizeAnswersStore -> nameGenderCache.putAll(runGenderizeAnswersStore.getAnswers()));
		s3GenderizeAnswersStoreProvider.ifAvailable(s3GenderizeAnswersStore -> nameGenderCache.putAll(s3GenderizeAnswersStore.getAnswers()));
	}

	public synchronized NameGenderDTO getNameGender(String name) {
		if (!nameGenderCache.containsKey(name)) {
			if (Instant.now().isBefore(limitedUntil)) {
				return null;
			}
			NameGenderDTO nameGenderDTO = callApi(name);
			if (nameGenderDTO == null) {
				return null;
			}
			nameGenderCache.put(name, nameGenderDTO);
			if (isFinal(nameGenderDTO)) {
				s3GenderizeAnswersStoreProvider.ifAvailable(s3GenderizeAnswersStore -> s3GenderizeAnswersStore.save(name, nameGenderDTO));
			} else {
				runGenderizeAnswersStoreProvider.ifAvailable(runGenderizeAnswersStore -> runGenderizeAnswersStore.save(name, nameGenderDTO));
			}
		}

		NameGenderDTO nameGenderDTO = nameGenderCache.get(name);
		return isComplete(nameGenderDTO) ? nameGenderDTO : null;
	}

	private static boolean isFinal(NameGenderDTO nameGenderDTO) {
		Float probability = nameGenderDTO.getProbability();
		return probability != null && (probability < HOPELESS_PROBABILITY
				|| nameGenderDTO.getGender() != null && probability >= MINIMAL_PROBABILITY);
	}

	private static boolean isComplete(NameGenderDTO nameGenderDTO) {
		return nameGenderDTO.getGender() != null && nameGenderDTO.getProbability() != null;
	}

	// exception messages are not logged, because they can contain the request URL, and with it the API key
	private NameGenderDTO callApi(String name) {
		ensureInterval();
		try {
			final ResponseEntity<NameGenderDTO> nameGenderDTOResponseEntity = StringUtils.isBlank(apiKey)
					? restTemplate.getForEntity(apiUrl + "?name={name}", NameGenderDTO.class, name)
					: restTemplate.getForEntity(apiUrl + "?name={name}&apikey={apikey}", NameGenderDTO.class, name, apiKey);
			callsCount++;
			if (callsCount % 10 == 0) {
				log.info("A total of {} calls were made to genderize.io API", callsCount);
			}
			return nameGenderDTOResponseEntity.getBody();
		} catch (HttpClientErrorException.TooManyRequests e) {
			stopUntilReset(e.getResponseHeaders());
		} catch (RestClientResponseException e) {
			log.warn("Genderize.io answered with status {} for name \"{}\".", e.getStatusCode(), name);
		} catch (RuntimeException e) {
			log.warn("Call to genderize.io failed for name \"{}\": {}.", name, e.getClass().getSimpleName());
		}
		return null;
	}

	private void stopUntilReset(HttpHeaders httpHeaders) {
		String limit = httpHeaders == null ? null : httpHeaders.getFirst(LIMIT_HEADER);
		long resetSeconds = NumberUtils.toLong(httpHeaders == null ? null : httpHeaders.getFirst(RESET_HEADER), DEFAULT_RESET.toSeconds());
		limitedUntil = Instant.now().plusSeconds(resetSeconds);
		log.warn("Genderize.io limit of {} names is used up. It will not be called until {}, so some genders may stay unknown.{}", limit,
				limitedUntil, StringUtils.isBlank(apiKey) ? " An API key in STAPI_GENDERIZE_API_KEY raises the limit." : "");
	}

	private void ensureInterval() {
		long diff = System.currentTimeMillis() - lastCallTime;

		if (diff < MINIMAL_INTERVAL) {
			long postpone = MINIMAL_INTERVAL - diff;
			log.info("Postponing call to genderize.io for another {} milliseconds.", postpone);
			try {
				Thread.sleep(postpone);
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
			}
		}

		lastCallTime = System.currentTimeMillis();
	}

}
