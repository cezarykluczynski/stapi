package com.cezarykluczynski.stapi.etl.common.service.step.check.snapshot;

import com.cezarykluczynski.stapi.etl.common.service.step.check.StepCheckProperties;
import com.google.common.base.Stopwatch;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.Strings;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

/**
 * Reads all records of an entity type from a STAPI REST API: uids from the search pages, then every record on its own, because only full
 * records have links. An incomplete snapshot would look like lost data, so anything that cannot be read is an error.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ApiSnapshotReader {

	private static final int PAGE_SIZE = 100;
	private static final String PAGE = "page";

	private final ApiConnector apiConnector;
	private final StepCheckProperties stepCheckProperties;

	public ApiSnapshot read(String apiUrl, EntityType entityType) {
		Stopwatch stopwatch = Stopwatch.createStarted();
		Set<String> uids = readUids(apiUrl, entityType);
		Map<String, JsonNode> records = readRecords(apiUrl, entityType, uids);
		log.info("Read {} records of type {} from {} in {} seconds.", records.size(), entityType, apiUrl, stopwatch.elapsed(TimeUnit.SECONDS));
		return new ApiSnapshot(entityType, records);
	}

	/**
	 * @return full record, if the API has it
	 */
	public Optional<JsonNode> readRecord(String apiUrl, EntityType entityType, String uid) {
		try {
			JsonNode response = apiConnector.get(createRecordUrl(apiUrl, entityType) + URLEncoder.encode(uid, StandardCharsets.UTF_8));
			// releases up to 2023-05 answer with null instead of status 404
			return response.valueStream().filter(JsonNode::isObject).findFirst();
		} catch (ApiRecordNotFoundException e) {
			return Optional.empty();
		}
	}

	private Set<String> readUids(String apiUrl, EntityType entityType) {
		Set<String> uids = new LinkedHashSet<>();
		int pageNumber = 0;
		int elementCount = 0;
		JsonNode page;
		do {
			JsonNode response = apiConnector.get(String.format("%s/search?pageNumber=%d&pageSize=%d",
					endpoint(apiUrl, entityType.getSearchVersion(), entityType), pageNumber, PAGE_SIZE));
			page = response.path(PAGE);
			if (!page.isObject()) {
				throw new ApiSnapshotException(String.format("Search response for %s from %s has no page.", entityType, apiUrl));
			}
			// the list is named after the entity, in plural
			for (JsonNode property : response) {
				if (property.isArray()) {
					property.forEach(element -> uids.add(element.path(SnapshotFields.UID).asString()));
					elementCount += property.size();
				}
			}
			pageNumber++;
		} while (!page.path("lastPage").asBoolean(true));
		int totalElements = page.path("totalElements").asInt();
		if (elementCount != totalElements) {
			throw new ApiSnapshotException(String.format("Search pages for %s from %s have %d records instead of %d.", entityType, apiUrl,
					elementCount, totalElements));
		}
		if (uids.size() != elementCount) {
			// a few trading cards belong to two decks, and have one record with the same uid for each
			log.info("{} records of type {} from {} have only {} different uids.", elementCount, entityType, apiUrl, uids.size());
		}
		return uids;
	}

	private Map<String, JsonNode> readRecords(String apiUrl, EntityType entityType, Set<String> uids) {
		String url = createRecordUrl(apiUrl, entityType);
		Map<String, JsonNode> records = new LinkedHashMap<>();
		try (ExecutorService executorService = Executors.newFixedThreadPool(stepCheckProperties.getParallelRequests())) {
			List<Future<JsonNode>> responses = new ArrayList<>();
			uids.forEach(uid -> responses.add(executorService.submit(() -> apiConnector.get(url + uid))));
			try {
				for (Future<JsonNode> response : responses) {
					// the only property, named after the entity
					JsonNode fullRecord = response.get().iterator().next();
					records.put(fullRecord.path(SnapshotFields.UID).asString(), fullRecord);
				}
			} catch (ExecutionException e) {
				executorService.shutdownNow();
				throw new ApiSnapshotException(String.format("Could not read all records of type %s from %s.", entityType, apiUrl), e.getCause());
			} catch (InterruptedException e) {
				executorService.shutdownNow();
				Thread.currentThread().interrupt();
				throw new ApiSnapshotException("Interrupted while reading records of type " + entityType, e);
			}
		}
		if (!records.keySet().equals(uids)) {
			throw new ApiSnapshotException(String.format("Records of type %s from %s do not match their search pages.", entityType, apiUrl));
		}
		return records;
	}

	private static String createRecordUrl(String apiUrl, EntityType entityType) {
		return endpoint(apiUrl, entityType.getFullVersion(), entityType) + "?uid=";
	}

	private static String endpoint(String apiUrl, int version, EntityType entityType) {
		return String.format("%s/api/v%d/rest/%s", Strings.CS.removeEnd(apiUrl, "/"), version, entityType.getApiName());
	}

}
