package com.cezarykluczynski.stapi.etl.mediawiki.cache.persistent

import com.cezarykluczynski.stapi.etl.mediawiki.api.enums.MediaWikiSource
import com.cezarykluczynski.stapi.etl.mediawiki.statistics.PageFetchEvent
import com.cezarykluczynski.stapi.etl.mediawiki.statistics.PageFetchStatistics
import spock.lang.Specification
import spock.lang.TempDir

import java.nio.file.Files
import java.nio.file.Path
import java.time.Instant
import java.util.stream.Collectors

class FilesystemPersistentPageCacheStoreTest extends Specification {

	private static final MediaWikiSource MEMORY_ALPHA_EN = MediaWikiSource.MEMORY_ALPHA_EN
	private static final MediaWikiSource MEMORY_BETA_EN = MediaWikiSource.MEMORY_BETA_EN
	private static final String TITLE = 'James T. Kirk'
	private static final String PAGE_BODY = '<api><parse title="James T. Kirk">Captain – ąęść</parse></api>'

	@TempDir
	private Path directory

	private PageFetchStatistics pageFetchStatistics

	private FilesystemPersistentPageCacheStore store

	void setup() {
		pageFetchStatistics = new PageFetchStatistics()
		store = new FilesystemPersistentPageCacheStore(new PersistentPageCacheProperties(enabled: true, directory: directory.toString()),
				pageFetchStatistics)
	}

	void "saves and loads a page, separately per source"() {
		when:
		store.savePage(MEMORY_ALPHA_EN, TITLE, PAGE_BODY)

		then:
		store.loadPage(MEMORY_ALPHA_EN, TITLE) == PAGE_BODY
		store.loadPage(MEMORY_BETA_EN, TITLE) == null
		store.loadPage(MEMORY_ALPHA_EN, 'Spock') == null
		allFiles().every { !it.toString().endsWith('.tmp') }
		pageFetchStatistics.get(PageFetchEvent.PERSISTENT_STORE_READ_HIT) == 1
		pageFetchStatistics.get(PageFetchEvent.PERSISTENT_STORE_READ_MISS) == 2
		pageFetchStatistics.get(PageFetchEvent.PERSISTENT_STORE_WRITE_FAILURE) == 0
	}

	void "overwrites a page"() {
		when:
		store.savePage(MEMORY_ALPHA_EN, TITLE, 'old')
		store.savePage(MEMORY_ALPHA_EN, TITLE, PAGE_BODY)

		then:
		store.loadPage(MEMORY_ALPHA_EN, TITLE) == PAGE_BODY
	}

	void "deletes a page"() {
		given:
		store.savePage(MEMORY_ALPHA_EN, TITLE, PAGE_BODY)

		when:
		store.deletePage(MEMORY_ALPHA_EN, TITLE)
		store.deletePage(MEMORY_ALPHA_EN, 'never saved')

		then:
		store.loadPage(MEMORY_ALPHA_EN, TITLE) == null
	}

	void "returns null for a page file that cannot be read"() {
		given:
		store.savePage(MEMORY_ALPHA_EN, TITLE, PAGE_BODY)
		Path pageFile = allFiles().find { it.toString().endsWith('.xml.gz') }
		Files.writeString(pageFile, 'not gzip')

		expect:
		store.loadPage(MEMORY_ALPHA_EN, TITLE) == null
		pageFetchStatistics.get(PageFetchEvent.PERSISTENT_STORE_READ_FAILURE) == 1
		pageFetchStatistics.get(PageFetchEvent.PERSISTENT_STORE_READ_HIT) == 0
	}

	void "counts a page that cannot be written, and does not throw"() {
		given: 'a file where the pages directory should be'
		Files.createDirectories(directory.resolve('memory_alpha_en'))
		Files.writeString(directory.resolve('memory_alpha_en').resolve('pages'), 'not a directory')

		when:
		store.savePage(MEMORY_ALPHA_EN, TITLE, PAGE_BODY)

		then:
		notThrown(Exception)
		pageFetchStatistics.get(PageFetchEvent.PERSISTENT_STORE_WRITE_FAILURE) == 1
	}

	void "counts a manifest that cannot be written, and does not throw"() {
		given: 'a directory where the manifest file should be'
		Files.createDirectories(directory.resolve('memory_alpha_en').resolve('manifest.tsv.gz').resolve('child'))

		when:
		store.saveManifest(MEMORY_ALPHA_EN, [(TITLE): Instant.now()])

		then:
		notThrown(Exception)
		pageFetchStatistics.get(PageFetchEvent.PERSISTENT_STORE_WRITE_FAILURE) == 1
	}

	void "counts a page that cannot be deleted, and does not throw"() {
		given: 'a non-empty directory where the page file is'
		store.savePage(MEMORY_ALPHA_EN, TITLE, PAGE_BODY)
		Path pageFile = allFiles().find { it.toString().endsWith('.xml.gz') }
		Files.delete(pageFile)
		Files.createDirectories(pageFile.resolve('child'))

		when:
		store.deletePage(MEMORY_ALPHA_EN, TITLE)

		then:
		notThrown(Exception)
		pageFetchStatistics.get(PageFetchEvent.PERSISTENT_STORE_DELETE_FAILURE) == 1
	}

	void "saves and loads a manifest, separately per source"() {
		given:
		Map<String, Instant> fetchTimes = [(TITLE): Instant.ofEpochMilli(1765792800000L), 'Spock': Instant.ofEpochMilli(1765792900000L)]

		when:
		store.saveManifest(MEMORY_ALPHA_EN, fetchTimes)

		then:
		store.loadManifest(MEMORY_ALPHA_EN) == fetchTimes
		store.loadManifest(MEMORY_BETA_EN) == [:]
		allFiles().every { !it.toString().endsWith('.tmp') }
	}

	void "returns an empty manifest when it cannot be read"() {
		given:
		store.saveManifest(MEMORY_ALPHA_EN, [(TITLE): Instant.now()])
		Path manifestFile = allFiles().find { it.fileName.toString() == 'manifest.tsv.gz' }
		Files.writeString(manifestFile, 'not gzip')

		expect:
		store.loadManifest(MEMORY_ALPHA_EN) == [:]
		pageFetchStatistics.get(PageFetchEvent.PERSISTENT_STORE_READ_FAILURE) == 1
	}

	private List<Path> allFiles() {
		Files.walk(directory).withCloseable { it.filter { Files.isRegularFile(it) }.collect(Collectors.toList()) }
	}

}
