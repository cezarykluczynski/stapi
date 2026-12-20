package com.cezarykluczynski.stapi.etl.common.listener;

import com.cezarykluczynski.stapi.etl.common.service.step.ChunkLogger;
import com.cezarykluczynski.stapi.etl.common.service.step.StepLogger;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.batch.core.ExitStatus;
import org.springframework.batch.core.listener.ChunkListener;
import org.springframework.batch.core.listener.StepExecutionListener;
import org.springframework.batch.core.scope.context.ChunkContext;
import org.springframework.batch.core.step.StepExecution;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Comes first in order, because after a step listeners are called in reverse, and the step diff and report made here need everything
 * that other listeners save, like titles from list pages.
 */
@Slf4j
@Service
@Order(Ordered.HIGHEST_PRECEDENCE)
@RequiredArgsConstructor
public class CommonStepExecutionListener implements StepExecutionListener, ChunkListener {

	private final List<StepLogger> stepLoggerList;
	private final List<ChunkLogger> chunkLoggerList;

	@Override
	public void beforeStep(StepExecution stepExecution) {
		stepLoggerList.forEach(stepLogger -> stepLogger.stepStarted(stepExecution));
	}

	@Override
	public ExitStatus afterStep(StepExecution stepExecution) {
		// a failing logger must not stop the others, e.g. saving the persistent page cache after a failed step diff
		for (StepLogger stepLogger : stepLoggerList) {
			try {
				stepLogger.stepEnded(stepExecution);
			} catch (RuntimeException e) {
				log.error("Step logger {} failed after step {}", stepLogger.getClass().getSimpleName(), stepExecution.getStepName(), e);
			}
		}
		return null;
	}

	@Override
	public void afterChunk(ChunkContext context) {
		chunkLoggerList.forEach(chunkLogger -> chunkLogger.afterChunk(context));
	}

}
