package com.cezarykluczynski.stapi.etl.mediawiki.cache.persistent

import com.cezarykluczynski.stapi.etl.mediawiki.api.enums.MediaWikiSource
import spock.lang.Specification

import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.time.Instant

class PersistentPageCacheLayoutTest extends Specification {

	void "returns manifest path per source"() {
		expect:
		PersistentPageCacheLayout.manifestPath(MediaWikiSource.MEMORY_ALPHA_EN) == 'memory_alpha_en/manifest.tsv.gz'
	}

	void "returns page path from the hash of the title"() {
		given:
		String hash = MessageDigest.getInstance('SHA-256').digest('Spock'.getBytes(StandardCharsets.UTF_8)).encodeHex()

		expect:
		PersistentPageCacheLayout.pagePath(MediaWikiSource.MEMORY_BETA_EN, 'Spock') == "memory_beta_en/pages/${hash.substring(0, 2)}/${hash}.xml.gz"
	}

	void "compresses and decompresses content"() {
		given:
		byte[] content = ('Spock' * 1000).bytes

		when:
		byte[] compressed = PersistentPageCacheLayout.gzip(content)

		then:
		compressed.length < content.length
		PersistentPageCacheLayout.gunzip(compressed) == content
	}

	void "writes and reads manifest"() {
		given:
		Map<String, Instant> fetchTimes = ['Spock': Instant.ofEpochMilli(1000L), 'James T. Kirk': Instant.ofEpochMilli(2000L)]
		ByteArrayOutputStream outputStream = new ByteArrayOutputStream()

		when:
		PersistentPageCacheLayout.writeManifest(fetchTimes, outputStream)
		Map<String, Instant> readFetchTimes = PersistentPageCacheLayout.readManifest(new ByteArrayInputStream(outputStream.toByteArray()))

		then:
		new String(outputStream.toByteArray(), StandardCharsets.UTF_8).split('\n') as Set == ['1000\tSpock', '2000\tJames T. Kirk'] as Set
		readFetchTimes == fetchTimes
	}

}
