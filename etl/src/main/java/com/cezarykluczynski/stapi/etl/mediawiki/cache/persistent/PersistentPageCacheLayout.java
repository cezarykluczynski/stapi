package com.cezarykluczynski.stapi.etl.mediawiki.cache.persistent;

import com.cezarykluczynski.stapi.etl.mediawiki.api.enums.MediaWikiSource;
import com.google.common.collect.Maps;
import com.google.common.hash.Hashing;
import org.apache.commons.lang3.StringUtils;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/**
 * Layout shared by all persistent page cache stores, so a cache can be moved between them: per source, pages are kept as
 * {@code <source>/pages/<ab>/<sha256 of title>.xml.gz}, and a manifest {@code <source>/manifest.tsv.gz} has one
 * {@code <fetch start epoch millis><TAB><title>} line per page.
 */
final class PersistentPageCacheLayout {

	private static final String SEPARATOR = "/";
	private static final String MANIFEST = "manifest.tsv.gz";
	private static final String PAGES = "pages";
	private static final String PAGE_EXTENSION = ".xml.gz";
	private static final String MANIFEST_SEPARATOR = "\t";
	private static final int HASH_DIRECTORY_LENGTH = 2;

	private PersistentPageCacheLayout() {
	}

	static String manifestPath(MediaWikiSource mediaWikiSource) {
		return sourceDirectory(mediaWikiSource) + SEPARATOR + MANIFEST;
	}

	static String pagePath(MediaWikiSource mediaWikiSource, String title) {
		String hash = Hashing.sha256().hashString(title, StandardCharsets.UTF_8).toString();
		return String.join(SEPARATOR, sourceDirectory(mediaWikiSource), PAGES, hash.substring(0, HASH_DIRECTORY_LENGTH), hash + PAGE_EXTENSION);
	}

	/**
	 * Writes the manifest, uncompressed; the stores compress it.
	 */
	static void writeManifest(Map<String, Instant> fetchTimes, OutputStream outputStream) throws IOException {
		Writer writer = new OutputStreamWriter(outputStream, StandardCharsets.UTF_8);
		for (Map.Entry<String, Instant> entry : fetchTimes.entrySet()) {
			writer.write(entry.getValue().toEpochMilli() + MANIFEST_SEPARATOR + entry.getKey() + "\n");
		}
		writer.flush();
	}

	/**
	 * Reads an uncompressed manifest.
	 */
	static Map<String, Instant> readManifest(InputStream inputStream) throws IOException {
		Map<String, Instant> fetchTimes = Maps.newHashMap();
		BufferedReader reader = new BufferedReader(new InputStreamReader(inputStream, StandardCharsets.UTF_8));
		String line;
		while ((line = reader.readLine()) != null) {
			fetchTimes.put(StringUtils.substringAfter(line, MANIFEST_SEPARATOR),
					Instant.ofEpochMilli(Long.parseLong(StringUtils.substringBefore(line, MANIFEST_SEPARATOR))));
		}
		return fetchTimes;
	}

	static byte[] gzip(byte[] content) throws IOException {
		ByteArrayOutputStream compressed = new ByteArrayOutputStream();
		try (GZIPOutputStream outputStream = new GZIPOutputStream(compressed)) {
			outputStream.write(content);
		}
		return compressed.toByteArray();
	}

	static byte[] gunzip(byte[] compressed) throws IOException {
		try (GZIPInputStream inputStream = new GZIPInputStream(new ByteArrayInputStream(compressed))) {
			return inputStream.readAllBytes();
		}
	}

	private static String sourceDirectory(MediaWikiSource mediaWikiSource) {
		return mediaWikiSource.name().toLowerCase(Locale.ROOT);
	}

}
