package com.cezarykluczynski.stapi.etl.common.service.step.check.snapshot;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

/**
 * Reads JSON from a STAPI REST API, and tries again after a failure. Reads JSON trees instead of using the generated client, so that all fields
 * are compared, also those that the client does not know.
 */
@Slf4j
@Service
public class ApiConnector {

	private static final int ATTEMPTS = 4;
	private static final int STATUS_OK = 200;
	private static final int STATUS_NOT_FOUND = 404;
	private static final int STATUS_SERVER_ERROR = 500;

	private final ObjectMapper objectMapper;
	private final HttpClient httpClient;
	private final Duration firstDelay;

	@Autowired
	public ApiConnector(ObjectMapper objectMapper) {
		this(objectMapper, HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).connectTimeout(Duration.ofSeconds(20)).build(),
				Duration.ofSeconds(2));
	}

	ApiConnector(ObjectMapper objectMapper, HttpClient httpClient, Duration firstDelay) {
		this.objectMapper = objectMapper;
		this.httpClient = httpClient;
		this.firstDelay = firstDelay;
	}

	public JsonNode get(String url) {
		IOException lastFailure = null;
		for (int attempt = 1; attempt <= ATTEMPTS; attempt++) {
			try {
				if (attempt > 1) {
					Thread.sleep(firstDelay.multipliedBy(1L << attempt - 2));
				}
				return read(url);
			} catch (IOException e) {
				log.info("Reading {} failed, attempt {} of {}: {}.", url, attempt, ATTEMPTS, e.toString());
				lastFailure = e;
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
				throw new ApiSnapshotException("Interrupted while reading " + url, e);
			}
		}
		throw new ApiSnapshotException("Could not read " + url, lastFailure);
	}

	private JsonNode read(String url) throws IOException, InterruptedException {
		HttpRequest httpRequest = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofMinutes(1)).build();
		HttpResponse<String> httpResponse = httpClient.send(httpRequest, HttpResponse.BodyHandlers.ofString());
		if (httpResponse.statusCode() >= STATUS_SERVER_ERROR) {
			throw new IOException("status " + httpResponse.statusCode());
		}
		if (httpResponse.statusCode() != STATUS_OK) {
			String message = String.format("Could not read %s, status %d", url, httpResponse.statusCode());
			throw httpResponse.statusCode() == STATUS_NOT_FOUND ? new ApiRecordNotFoundException(message) : new ApiSnapshotException(message);
		}
		try {
			return objectMapper.readTree(httpResponse.body());
		} catch (JacksonException e) {
			throw new IOException("response is not JSON", e);
		}
	}

}
