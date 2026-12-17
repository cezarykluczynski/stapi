package com.cezarykluczynski.stapi.etl.mediawiki.cache.persistent;

import com.cezarykluczynski.stapi.etl.mediawiki.api.enums.MediaWikiSource;
import com.cezarykluczynski.stapi.etl.mediawiki.statistics.PageFetchEvent;
import com.cezarykluczynski.stapi.etl.mediawiki.statistics.PageFetchStatistics;
import com.google.common.collect.Maps;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.util.Map;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/**
 * Keeps pages in a local directory, in the layout described in {@link PersistentPageCacheLayout}.
 * Files are written to a temporary file first and then moved, so an interrupted run never leaves a half-written file.
 * Reads, read and write failures are counted in PageFetchStatistics; failures are also logged, and never stop the ETL.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@ConditionalOnProperty(value = "etl.persistent-page-cache.store", havingValue = PersistentPageCacheProperties.STORE_FILESYSTEM,
		matchIfMissing = true)
public class FilesystemPersistentPageCacheStore implements PersistentPageCacheStore {

	private static final String TEMPORARY_EXTENSION = ".tmp";

	private final PersistentPageCacheProperties persistentPageCacheProperties;

	private final PageFetchStatistics pageFetchStatistics;

	@Override
	public Map<String, Instant> loadManifest(MediaWikiSource mediaWikiSource) {
		Path manifest = manifestPath(mediaWikiSource);
		if (!Files.exists(manifest)) {
			return Maps.newHashMap();
		}
		try (GZIPInputStream inputStream = new GZIPInputStream(Files.newInputStream(manifest))) {
			return PersistentPageCacheLayout.readManifest(inputStream);
		} catch (IOException | RuntimeException e) {
			pageFetchStatistics.record(PageFetchEvent.PERSISTENT_STORE_READ_FAILURE);
			log.error("Could not read persistent page cache manifest {}, starting with an empty cache", manifest, e);
			return Maps.newHashMap();
		}
	}

	@Override
	public void saveManifest(MediaWikiSource mediaWikiSource, Map<String, Instant> fetchTimes) {
		Path manifest = manifestPath(mediaWikiSource);
		try {
			writeAtomically(manifest, outputStream -> PersistentPageCacheLayout.writeManifest(fetchTimes, outputStream));
		} catch (IOException e) {
			pageFetchStatistics.record(PageFetchEvent.PERSISTENT_STORE_WRITE_FAILURE);
			log.error("Could not save persistent page cache manifest {}", manifest, e);
		}
	}

	@Override
	public String loadPage(MediaWikiSource mediaWikiSource, String title) {
		Path page = pagePath(mediaWikiSource, title);
		if (!Files.exists(page)) {
			pageFetchStatistics.record(PageFetchEvent.PERSISTENT_STORE_READ_MISS);
			return null;
		}
		try (GZIPInputStream inputStream = new GZIPInputStream(Files.newInputStream(page))) {
			String pageBody = new String(inputStream.readAllBytes(), StandardCharsets.UTF_8);
			pageFetchStatistics.record(PageFetchEvent.PERSISTENT_STORE_READ_HIT);
			return pageBody;
		} catch (IOException e) {
			pageFetchStatistics.record(PageFetchEvent.PERSISTENT_STORE_READ_FAILURE);
			log.warn("Could not read page {} from persistent page cache file {}", title, page, e);
			return null;
		}
	}

	@Override
	public void savePage(MediaWikiSource mediaWikiSource, String title, String pageBody) {
		Path page = pagePath(mediaWikiSource, title);
		try {
			writeAtomically(page, outputStream -> outputStream.write(pageBody.getBytes(StandardCharsets.UTF_8)));
		} catch (IOException e) {
			pageFetchStatistics.record(PageFetchEvent.PERSISTENT_STORE_WRITE_FAILURE);
			log.error("Could not save page {} to persistent page cache file {}", title, page, e);
		}
	}

	@Override
	public void deletePage(MediaWikiSource mediaWikiSource, String title) {
		Path page = pagePath(mediaWikiSource, title);
		try {
			Files.deleteIfExists(page);
		} catch (IOException e) {
			pageFetchStatistics.record(PageFetchEvent.PERSISTENT_STORE_DELETE_FAILURE);
			log.warn("Could not delete persistent page cache file {}", page, e);
		}
	}

	private Path manifestPath(MediaWikiSource mediaWikiSource) {
		return Paths.get(persistentPageCacheProperties.getDirectory()).resolve(PersistentPageCacheLayout.manifestPath(mediaWikiSource));
	}

	private Path pagePath(MediaWikiSource mediaWikiSource, String title) {
		return Paths.get(persistentPageCacheProperties.getDirectory()).resolve(PersistentPageCacheLayout.pagePath(mediaWikiSource, title));
	}

	private static void writeAtomically(Path target, GzipContentWriter contentWriter) throws IOException {
		Path directory = target.toAbsolutePath().getParent();
		if (directory != null) {
			Files.createDirectories(directory);
		}
		Path temporary = target.resolveSibling(target.getFileName() + TEMPORARY_EXTENSION);
		try (GZIPOutputStream outputStream = new GZIPOutputStream(Files.newOutputStream(temporary))) {
			contentWriter.write(outputStream);
		}
		Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
	}

	@FunctionalInterface
	private interface GzipContentWriter {

		void write(OutputStream outputStream) throws IOException;

	}

}
