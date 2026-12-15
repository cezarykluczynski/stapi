package com.cezarykluczynski.stapi.etl.mediawiki.cache.persistent;

import com.cezarykluczynski.stapi.etl.mediawiki.api.enums.MediaWikiSource;
import com.cezarykluczynski.stapi.etl.mediawiki.statistics.PageFetchEvent;
import com.cezarykluczynski.stapi.etl.mediawiki.statistics.PageFetchStatistics;
import com.google.common.collect.Maps;
import com.google.common.hash.Hashing;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/**
 * Keeps pages in a local directory: {@code <directory>/<source>/pages/<ab>/<sha256 of title>.xml.gz}, and per source a
 * manifest {@code <directory>/<source>/manifest.tsv.gz} with one {@code <fetch start epoch millis><TAB><title>} line per page.
 * Files are written to a temporary file first and then moved, so an interrupted run never leaves a half-written file.
 * Reads, read and write failures are counted in PageFetchStatistics; failures are also logged, and never stop the ETL.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FilesystemPersistentPageCacheStore implements PersistentPageCacheStore {

	private static final String MANIFEST = "manifest.tsv.gz";
	private static final String PAGES = "pages";
	private static final String PAGE_EXTENSION = ".xml.gz";
	private static final String TEMPORARY_EXTENSION = ".tmp";
	private static final String SEPARATOR = "\t";
	private static final int HASH_DIRECTORY_LENGTH = 2;

	private final PersistentPageCacheProperties persistentPageCacheProperties;

	private final PageFetchStatistics pageFetchStatistics;

	@Override
	public Map<String, Instant> loadManifest(MediaWikiSource mediaWikiSource) {
		Map<String, Instant> fetchTimes = Maps.newHashMap();
		Path manifest = sourceDirectory(mediaWikiSource).resolve(MANIFEST);
		if (!Files.exists(manifest)) {
			return fetchTimes;
		}
		try (BufferedReader reader = new BufferedReader(new InputStreamReader(new GZIPInputStream(Files.newInputStream(manifest)),
				StandardCharsets.UTF_8))) {
			String line;
			while ((line = reader.readLine()) != null) {
				fetchTimes.put(StringUtils.substringAfter(line, SEPARATOR),
						Instant.ofEpochMilli(Long.parseLong(StringUtils.substringBefore(line, SEPARATOR))));
			}
			return fetchTimes;
		} catch (IOException | RuntimeException e) {
			pageFetchStatistics.record(PageFetchEvent.PERSISTENT_STORE_READ_FAILURE);
			log.error("Could not read persistent page cache manifest {}, starting with an empty cache", manifest, e);
			return Maps.newHashMap();
		}
	}

	@Override
	public void saveManifest(MediaWikiSource mediaWikiSource, Map<String, Instant> fetchTimes) {
		Path manifest = sourceDirectory(mediaWikiSource).resolve(MANIFEST);
		try {
			writeAtomically(manifest, outputStream -> {
				Writer writer = new OutputStreamWriter(outputStream, StandardCharsets.UTF_8);
				for (Map.Entry<String, Instant> entry : fetchTimes.entrySet()) {
					writer.write(entry.getValue().toEpochMilli() + SEPARATOR + entry.getKey() + "\n");
				}
				writer.flush();
			});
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

	private Path sourceDirectory(MediaWikiSource mediaWikiSource) {
		return Paths.get(persistentPageCacheProperties.getDirectory()).resolve(mediaWikiSource.name().toLowerCase(Locale.ROOT));
	}

	private Path pagePath(MediaWikiSource mediaWikiSource, String title) {
		String hash = Hashing.sha256().hashString(title, StandardCharsets.UTF_8).toString();
		return sourceDirectory(mediaWikiSource).resolve(PAGES).resolve(hash.substring(0, HASH_DIRECTORY_LENGTH)).resolve(hash + PAGE_EXTENSION);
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
