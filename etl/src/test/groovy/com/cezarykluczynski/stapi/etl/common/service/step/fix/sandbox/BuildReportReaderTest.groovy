package com.cezarykluczynski.stapi.etl.common.service.step.fix.sandbox

import com.cezarykluczynski.stapi.etl.common.service.step.fix.StepFixProperties
import spock.lang.Specification

class BuildReportReaderTest extends Specification {

	Sandbox sandboxMock = Mock()
	BuildReportReader buildReportReader = new BuildReportReader(new StepFixProperties(), sandboxMock)

	void "reads findings"() {
		when:
		List<String> findings = buildReportReader.read('etl')

		then:
		1 * sandboxMock.run { it.directory() == 'code' && it.arguments() == ['cat', 'etl/build/reports/codenarc/test.html'] } >> new SandboxResult(0,
				['<h1>Report</h1><th>Source Line / Message</th>', '<td>ATest.groovy</td>  <td>LineLength</td>', '<h2>Rule Descriptions</h2>'])
		1 * sandboxMock.run { it.arguments() == ['cat', 'etl/build/reports/spotbugs/main/spotbugs.xml'] } >> new SandboxResult(0,
				['<BugInstance rank="1" type="NP_NULL">', '<SourceLine sourcefile="A.java" start="5"/>', '</BugInstance>',
						'<BugInstance type="EI"></BugInstance>'])
		0 * _
		findings.size() == 3
		findings[0].startsWith('CodeNarc: ')
		findings[0].contains('ATest.groovy LineLength')
		findings[1] == 'SpotBugs: NP_NULL <SourceLine sourcefile="A.java" start="5"/>'
		findings[2] == 'SpotBugs: EI '
	}

	void "reports without violations have no findings"() {
		when:
		List<String> findings = buildReportReader.read('etl')

		then:
		2 * sandboxMock.run(_ as SandboxCommand) >> new SandboxResult(0, ['<th>Source Line / Message</th></tr></table>', '<h2>Rule Descriptions</h2>'])
		0 * _
		findings.empty
	}

	void "missing reports have no findings"() {
		when:
		List<String> findings = buildReportReader.read('etl')

		then:
		2 * sandboxMock.run(_ as SandboxCommand) >> new SandboxResult(1, ['No such file'])
		0 * _
		findings.empty
	}

}
