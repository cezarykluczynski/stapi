package com.cezarykluczynski.stapi.etl.common.service.step.check.snapshot;

import com.cezarykluczynski.stapi.etl.common.service.step.check.StepCheckProperties;
import com.cezarykluczynski.stapi.etl.common.service.step.check.StepCheckStore;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/**
 * Records of the release. They are read from its API once in a run, which takes long, and then kept in the store.
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class ReleaseSnapshotProvider {

	private final ApiSnapshotReader apiSnapshotReader;
	private final ApiConnector apiConnector;
	private final StepCheckStore stepCheckStore;
	private final StepCheckProperties stepCheckProperties;
	private final ObjectMapper objectMapper;

	/**
	 * @return data version of the release, like 2026-12
	 */
	public String provideVersion() {
		return apiConnector.get(stepCheckProperties.getReleaseUrl() + "/api/v1/rest/common/dataVersion").path("dataVersion").asString();
	}

	public ApiSnapshot provide(EntityType entityType, String version) {
		// with the version, so that a new release in the middle of a run is not mixed with the old one
		String name = String.format("release/%s/%s.json.gz", version, entityType);
		return stepCheckStore.find(name)
				.map(content -> new ApiSnapshot(entityType, unpack(content)))
				.orElseGet(() -> {
					ApiSnapshot apiSnapshot = apiSnapshotReader.read(stepCheckProperties.getReleaseUrl(), entityType);
					save(name, apiSnapshot);
					return apiSnapshot;
				});
	}

	/**
	 * Only saves reading the records again, so nothing depends on it. The task that corrects steps has no right to save them.
	 */
	private void save(String name, ApiSnapshot apiSnapshot) {
		try {
			stepCheckStore.save(name, pack(apiSnapshot.records()));
		} catch (RuntimeException e) {
			log.warn("{} could not be saved, so it will be read again when it is needed: {}", name, e.toString());
		}
	}

	private byte[] pack(Map<String, JsonNode> records) {
		ByteArrayOutputStream content = new ByteArrayOutputStream();
		try (GZIPOutputStream gzipOutputStream = new GZIPOutputStream(content)) {
			gzipOutputStream.write(objectMapper.writeValueAsBytes(records));
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
		return content.toByteArray();
	}

	private Map<String, JsonNode> unpack(byte[] content) {
		Map<String, JsonNode> records = new LinkedHashMap<>();
		try (GZIPInputStream gzipInputStream = new GZIPInputStream(new ByteArrayInputStream(content))) {
			objectMapper.readTree(gzipInputStream.readAllBytes()).properties().forEach(entry -> records.put(entry.getKey(), entry.getValue()));
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
		return records;
	}

}
