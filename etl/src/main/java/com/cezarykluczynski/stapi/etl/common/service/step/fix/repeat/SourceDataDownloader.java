package com.cezarykluczynski.stapi.etl.common.service.step.fix.repeat;

import com.cezarykluczynski.stapi.etl.common.aws.S3ClientFactory;
import com.cezarykluczynski.stapi.etl.common.service.step.check.StepCheckStore;
import com.cezarykluczynski.stapi.etl.genderize.dto.NameGenderDTO;
import com.cezarykluczynski.stapi.etl.genderize.store.GenderizeAnswersS3Properties;
import com.cezarykluczynski.stapi.etl.genderize.store.RunGenderizeAnswersStore;
import com.cezarykluczynski.stapi.etl.mediawiki.cache.persistent.PersistentPageCacheS3Properties;
import com.google.common.collect.Maps;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.Strings;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.ListObjectsV2Request;
import software.amazon.awssdk.services.s3.model.ListObjectsV2Response;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.S3Object;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Downloads what the run got from the wikis and from genderize.io, because the code that repeats a step has no access to S3.
 */
@Slf4j
@Service
@RequiredArgsConstructor
class SourceDataDownloader {

	static final String PAGES = "pages";
	static final String ANSWERS = "genderize-answers.json";

	private static final String SEPARATOR = "/";
	private static final int THREADS = 32;
	private static final TypeReference<Map<String, NameGenderDTO>> ANSWERS_TYPE = new TypeReference<>() {
	};

	private final PersistentPageCacheS3Properties persistentPageCacheS3Properties;
	private final GenderizeAnswersS3Properties genderizeAnswersS3Properties;
	private final S3ClientFactory s3ClientFactory;
	private final StepCheckStore stepCheckStore;
	private final ObjectMapper objectMapper;

	/**
	 * @param directory gets the pages, in the layout of the persistent page cache, and a file with the answers
	 */
	void download(Path directory) {
		try (S3Client s3Client = s3ClientFactory.create("source data in S3", persistentPageCacheS3Properties.getRegion(),
				persistentPageCacheS3Properties.getProfile())) {
			int pageCount = downloadPages(s3Client, directory.resolve(PAGES));
			Map<String, NameGenderDTO> answers = findAnswers(s3Client);
			Files.write(directory.resolve(ANSWERS), objectMapper.writeValueAsBytes(answers));
			log.info("Downloaded {} files of the page cache and {} answers of genderize.io.", pageCount, answers.size());
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	private int downloadPages(S3Client s3Client, Path directory) throws IOException {
		String prefix = Strings.CS.removeEnd(Strings.CS.removeStart(persistentPageCacheS3Properties.getPrefix(), SEPARATOR), SEPARATOR) + SEPARATOR;
		Files.createDirectories(directory);
		List<String> keys = findKeys(s3Client, prefix);
		try (ExecutorService executorService = Executors.newFixedThreadPool(THREADS)) {
			CompletableFuture.allOf(keys.stream()
					.map(key -> CompletableFuture.runAsync(() -> downloadPage(s3Client, key, directory.resolve(Strings.CS.removeStart(key, prefix))),
							executorService))
					.toArray(CompletableFuture[]::new)).join();
		}
		return keys.size();
	}

	private void downloadPage(S3Client s3Client, String key, Path file) {
		try {
			Path parent = file.getParent();
			if (parent != null) {
				Files.createDirectories(parent);
			}
			s3Client.getObject(createRequest(persistentPageCacheS3Properties.getBucket(), key), file);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	private List<String> findKeys(S3Client s3Client, String prefix) {
		List<String> keys = new ArrayList<>();
		ListObjectsV2Request.Builder listObjectsV2RequestBuilder = ListObjectsV2Request.builder()
				.bucket(persistentPageCacheS3Properties.getBucket())
				.prefix(prefix);
		ListObjectsV2Response listObjectsV2Response;
		do {
			listObjectsV2Response = s3Client.listObjectsV2(listObjectsV2RequestBuilder.build());
			// the AWS console makes empty objects for folders
			listObjectsV2Response.contents().stream().map(S3Object::key).filter(key -> !key.endsWith(SEPARATOR)).forEach(keys::add);
			listObjectsV2RequestBuilder.continuationToken(listObjectsV2Response.nextContinuationToken());
		} while (Boolean.TRUE.equals(listObjectsV2Response.isTruncated()));
		return keys;
	}

	/**
	 * In the same order as in GenderizeClientConnectableImpl.
	 */
	private Map<String, NameGenderDTO> findAnswers(S3Client s3Client) {
		Map<String, NameGenderDTO> answers = Maps.newTreeMap();
		stepCheckStore.find(RunGenderizeAnswersStore.FILE_NAME).ifPresent(content -> answers.putAll(objectMapper.readValue(content, ANSWERS_TYPE)));
		try {
			answers.putAll(objectMapper.readValue(s3Client.getObjectAsBytes(createRequest(genderizeAnswersS3Properties.getBucket(),
					genderizeAnswersS3Properties.getKey())).asByteArray(), ANSWERS_TYPE));
		} catch (NoSuchKeyException e) {
			log.info("There are no answers of genderize.io shared by all runs.");
		}
		return answers;
	}

	private static GetObjectRequest createRequest(String bucket, String key) {
		return GetObjectRequest.builder().bucket(bucket).key(key).build();
	}

}
