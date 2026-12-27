package com.cezarykluczynski.stapi.etl.common.service.step.fix

import com.cezarykluczynski.stapi.etl.common.service.step.check.StepCheckResult
import com.cezarykluczynski.stapi.etl.common.service.step.check.compare.Difference
import com.cezarykluczynski.stapi.etl.common.service.step.check.compare.DifferenceGroup
import com.cezarykluczynski.stapi.etl.common.service.step.check.compare.DifferenceKind
import com.cezarykluczynski.stapi.etl.common.service.step.check.investigation.InvestigationReport
import com.cezarykluczynski.stapi.etl.common.service.step.check.investigation.StepInvestigation
import com.cezarykluczynski.stapi.etl.common.service.step.check.snapshot.EntityType
import spock.lang.Specification

import java.time.LocalDate

abstract class AbstractFixTaskTest extends Specification {

	static final Difference LOST = new Difference(EntityType.MAGAZINE, 'A', 'Trek', null, DifferenceKind.RECORD_REMOVED, null, null, null)
	static final Difference EDITED = new Difference(EntityType.MAGAZINE, 'B', 'Starlog', 'issues', DifferenceKind.VALUE_CHANGED, '1', '2', null)
	static final StepInvestigation.LogMessage LOG_MESSAGE = new StepInvestigation.LogMessage('L1', 'WARN', 5, 0, 'Parser: Oops')

	static FixTask createFixTask() {
		StepInvestigation stepInvestigation = new StepInvestigation('CREATE_MAGAZINES', 28, 43, null, null, null, LocalDate.EPOCH, 0, 0, null, null,
				[new DifferenceGroup('D1', EntityType.MAGAZINE, null, DifferenceKind.RECORD_REMOVED, null, [LOST]),
						new DifferenceGroup('D2', EntityType.MAGAZINE, 'issues', DifferenceKind.VALUE_CHANGED, null, [EDITED])], 0, [LOG_MESSAGE], [])
		new FixTask(createCheck([LOST, EDITED]), stepInvestigation)
	}

	static FixTask createFixTaskOfFailedStep() {
		new FixTask(StepCheckResult.ofFailedStep('CREATE_MAGAZINES', 28, 'java.lang.IllegalStateException: No title', [:]),
				new StepInvestigation('CREATE_MAGAZINES', 28, 43, null, null, null, LocalDate.EPOCH, 0, 0, null, null, [], 0, [LOG_MESSAGE], []))
	}

	static StepCheckResult createCheck(List<Difference> differences) {
		InvestigationReport report = new InvestigationReport('Lost magazines.', InvestigationReport.Verdict.SERIOUS, [
				new InvestigationReport.Finding(['D1', 'L1'], InvestigationReport.Cause.CODE_PROBLEM, InvestigationReport.Data.WRONG, true, 'Lost', 1),
				new InvestigationReport.Finding(['D2'], InvestigationReport.Cause.WIKI_EDIT, InvestigationReport.Data.RIGHT, false, 'Edited', 1)])
		new StepCheckResult(1, 'CREATE_MAGAZINES', 28, true, report, null, differences, 0, [:], 1, 0)
	}

}
