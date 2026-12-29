package com.cezarykluczynski.stapi.etl.mediawiki.cache.persistent

import spock.lang.Specification

import java.time.Instant

class PersistentPageCacheManifestTest extends Specification {

	private static final Instant FETCHED = Instant.parse('2026-12-01T12:00:00Z')

	void "gives pages to validate in groups of 50 that were fetched one after another"() {
		given: 'pages whose titles are in the opposite order than their fetch times'
		Map<String, Instant> fetchTimes = (1..120).collectEntries { [title(it), FETCHED.minusSeconds(it)] }
		PersistentPageCacheManifest manifest = new PersistentPageCacheManifest(fetchTimes, true)

		when: 'a page from the first group is needed'
		Map<String, Instant> first = manifest.findNotValidated(title(100))

		then: 'the oldest 50 pages are in it'
		first == (71..120).collectEntries { [title(it), FETCHED.minusSeconds(it)] }

		when: 'they were validated, and another page of this group is needed'
		manifest.markValidated(first.keySet())
		Map<String, Instant> again = manifest.findNotValidated(title(71))

		then:
		again == [:]

		when: 'a page of the last group, which is smaller, is needed'
		Map<String, Instant> last = manifest.findNotValidated(title(1))

		then:
		last.keySet() == (1..20).collect { title(it) } as Set
		manifest.fetchTimes == fetchTimes
	}

	void "does not validate pages that were fetched again or removed in the meantime"() {
		given:
		PersistentPageCacheManifest manifest = new PersistentPageCacheManifest([Kirk: FETCHED, Spock: FETCHED, Sulu: FETCHED], true)

		when:
		manifest.put('Kirk', FETCHED.plusSeconds(60))
		manifest.remove('Sulu')

		then:
		manifest.findNotValidated('Kirk') == [:]
		manifest.findNotValidated('Sulu') == [:]
		manifest.findNotValidated('Spock') == [Spock: FETCHED]
		manifest.fetchTimes == [Kirk: FETCHED.plusSeconds(60), Spock: FETCHED]
		manifest.contains('Kirk')
		!manifest.contains('Sulu')
	}

	void "has nothing to validate for pages it does not contain"() {
		expect:
		new PersistentPageCacheManifest([Kirk: FETCHED], true).findNotValidated('Uhura') == [:]
	}

	void "has nothing to validate when validation is off"() {
		given:
		PersistentPageCacheManifest manifest = new PersistentPageCacheManifest([Kirk: FETCHED], false)

		expect:
		manifest.contains('Kirk')
		manifest.findNotValidated('Kirk') == [:]
	}

	private static String title(int number) {
		String.format('Page %03d', number)
	}

}
