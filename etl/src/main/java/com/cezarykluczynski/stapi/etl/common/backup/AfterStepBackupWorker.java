package com.cezarykluczynski.stapi.etl.common.backup;

import com.cezarykluczynski.stapi.etl.configuration.job.properties.StepProperties;
import org.springframework.batch.core.step.StepExecution;

public interface AfterStepBackupWorker {

	boolean supports(String driveClassName);

	/**
	 * @return whether the backup was made (and uploaded, when checkpoints in S3 are enabled)
	 */
	boolean backupStep(StepExecution stepExecution, StepProperties stepProperties);

}
