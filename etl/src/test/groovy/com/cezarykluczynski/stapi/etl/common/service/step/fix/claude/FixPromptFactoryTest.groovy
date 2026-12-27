package com.cezarykluczynski.stapi.etl.common.service.step.fix.claude

import com.cezarykluczynski.stapi.etl.common.service.step.fix.AbstractFixTaskTest
import com.cezarykluczynski.stapi.etl.common.service.step.fix.repeat.StepRepeat

class FixPromptFactoryTest extends AbstractFixTaskTest {

	void "tells what to correct, and whether it appeared again"() {
		expect:
		new FixPromptFactory().create(createFixTask(), 'abc', new StepRepeat('CREATE_MAGAZINES', null, false, [EDITED], [:], []))
				.normalize() == '''\
Step 28 of 43: CREATE_MAGAZINES, stopped by its check
Code: commit abc

REPORT OF THE CHECK
Lost magazines.

FINDINGS TO CORRECT
D1, L1, CODE_PROBLEM: Lost
  D1, 1 records:
    MAGAZINE RECORD_REMOVED: Trek
  L1, WARN, 5 times: Parser: Oops

FINDINGS THAT NEED NO CHANGE
D2, WIKI_EDIT: Edited

REPEATED WITHOUT CHANGES
The step ran again alone, from the checkpoint before it and in a new process. 0 of the 1 \
differences to correct appeared again. The tools show the data and the log of this repetition.

Correct the problem and submit the change, or explain why none is right.'''
	}

	void "tells why the step failed"() {
		expect:
		new FixPromptFactory().create(createFixTaskOfFailedStep(), 'abc', new StepRepeat('CREATE_MAGAZINES', 'Exit code 2.', true, [], [:], []))
				.normalize() == '''\
Step 28 of 43: CREATE_MAGAZINES, failed with an error
Code: commit abc

ERROR IN THE RUN, WITH ITS CAUSE FIRST
java.lang.IllegalStateException: No title

WARNINGS AND ERRORS THAT THE PREVIOUS RUN DID NOT HAVE
L1, WARN, 5 times: Parser: Oops

REPEATED WITHOUT CHANGES
The step ran again alone, from the checkpoint before it, in a new process and with the same pages. Exit code 2.
The tools show the log of this repetition, and the data that the step had saved until then. It was not compared with the release.

Correct the problem and submit the change, or explain why none is right.'''
	}

}
