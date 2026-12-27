package com.cezarykluczynski.stapi.etl.common.service.step.fix

import com.cezarykluczynski.stapi.etl.common.service.step.check.StepCheckStore
import com.cezarykluczynski.stapi.etl.common.service.step.fix.claude.FixSubmission
import tools.jackson.databind.json.JsonMapper

class StepFixStoreTest extends AbstractFixTaskTest {

	static final String FOLDER = 'fixes/step_28_CREATE_MAGAZINES/'

	StepCheckStore stepCheckStoreMock = Mock()
	StepFixCosts stepFixCostsMock = Mock()
	StepFixStore stepFixStore = new StepFixStore(stepCheckStoreMock, stepFixCostsMock, JsonMapper.builder().build())

	void "saves a correction under the next number"() {
		given:
		String json = null
		String latest = null

		when:
		stepFixStore.save(result(successful), patch)

		then:
		1 * stepCheckStoreMock.find(FOLDER + '1/fix.json') >> Optional.of([] as byte[])
		1 * stepCheckStoreMock.find(FOLDER + '2/fix.json') >> Optional.empty()
		(patch ? 1 : 0) * stepCheckStoreMock.save(FOLDER + '2/fix.' + extension, 'patch'.bytes)
		1 * stepCheckStoreMock.save(FOLDER + '2/fix.json', _ as byte[]) >> { String name, byte[] content -> json = new String(content) }

		then: 'the summary follows, so it never names a correction that is not there'
		1 * stepCheckStoreMock.save('fixes/latest.json', _ as byte[]) >> { String name, byte[] content -> latest = new String(content) }
		0 * _
		json.contains('CREATE_MAGAZINES')
		latest.contains('"fix":"step_28_CREATE_MAGAZINES/2"')
		latest.contains('"successful":' + successful)

		where:
		successful | patch   | extension
		true       | 'patch' | 'patch'
		false      | 'patch' | 'rejected.patch'
		false      | null    | ''
	}

	void "counts corrections of a step"() {
		when:
		int count = stepFixStore.count(createCheck([]))

		then:
		3 * stepCheckStoreMock.find { it.startsWith(FOLDER) } >>> [Optional.of([] as byte[]), Optional.of([] as byte[]), Optional.empty()]
		0 * _
		count == 2
	}

	void "adds up costs"() {
		when:
		stepFixStore.addCost(2d)
		double total = stepFixStore.totalCost

		then:
		1 * stepFixCostsMock.add(2d)
		1 * stepFixCostsMock.total >> 3d
		0 * _
		total == 3d
	}

	private static StepFixResult result(boolean successful) {
		new StepFixResult(1, 'CREATE_MAGAZINES', 28, successful, null, 'abc', 'Title', 'Text', [new FixSubmission.NotCorrected('D2', 'Reason')], [],
				null, 1, 1)
	}

}
