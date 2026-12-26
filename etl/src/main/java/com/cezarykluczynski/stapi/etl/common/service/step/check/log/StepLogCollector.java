package com.cezarykluczynski.stapi.etl.common.service.step.check.log;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.LoggerContext;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.AppenderBase;
import com.cezarykluczynski.stapi.etl.common.service.step.check.StepCheckProperties;
import lombok.RequiredArgsConstructor;
import org.slf4j.ILoggerFactory;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.stereotype.Service;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Keeps what the application logs, so that it can be searched, and counts kinds of warnings and errors.
 */
@Service
@RequiredArgsConstructor
public class StepLogCollector implements InitializingBean {

	private static final int MAX_LINES = 200_000;

	/**
	 * Checks themselves, and validation, whose result is in the first message for Claude anyway.
	 */
	private static final List<String> IGNORED_LOGGERS = List.of("com.cezarykluczynski.stapi.etl.common.service.step.check",
			"com.cezarykluczynski.stapi.etl.configuration.job.success");

	/**
	 * Warns about cookies of the wikis with every request.
	 */
	private static final String NOISY_LOGGER = "org.apache.http.client.protocol.ResponseProcessCookies";

	private final StepCheckProperties stepCheckProperties;

	private final Deque<String> lines = new ArrayDeque<>();
	private final Map<String, Integer> patterns = new TreeMap<>();

	@Override
	public void afterPropertiesSet() {
		ILoggerFactory loggerFactory = LoggerFactory.getILoggerFactory();
		if (stepCheckProperties.isEnabled() && loggerFactory instanceof LoggerContext loggerContext) {
			AppenderBase<ILoggingEvent> appender = new AppenderBase<>() {

				@Override
				protected void append(ILoggingEvent loggingEvent) {
					collect(loggingEvent);
				}

			};
			appender.setContext(loggerContext);
			appender.start();
			// messages of loggers that are not additive, like the one of this application, do not reach the root logger
			loggerContext.getLoggerList().stream()
					.filter(logger -> !logger.isAdditive() || Logger.ROOT_LOGGER_NAME.equals(logger.getName()))
					.forEach(logger -> logger.addAppender(appender));
		}
	}

	/**
	 * @return all lines from INFO up, logged since the application started
	 */
	public synchronized List<String> getLines() {
		return List.copyOf(lines);
	}

	/**
	 * @return kinds of warnings and errors, like "WARN Classname: No page #", with their counts, since the last call of {@link #reset()}
	 */
	public synchronized Map<String, Integer> getPatterns() {
		return Map.copyOf(patterns);
	}

	public synchronized void reset() {
		patterns.clear();
	}

	synchronized void collect(ILoggingEvent loggingEvent) {
		if (!loggingEvent.getLevel().isGreaterOrEqual(Level.INFO) || NOISY_LOGGER.equals(loggingEvent.getLoggerName())) {
			return;
		}
		String loggerName = loggingEvent.getLoggerName();
		String message = String.format("%s %s: %s%s", loggingEvent.getLevel(), loggerName.substring(loggerName.lastIndexOf('.') + 1),
				loggingEvent.getFormattedMessage(), describeThrowable(loggingEvent));
		lines.add(loggingEvent.getInstant() + " " + message);
		if (lines.size() > MAX_LINES) {
			lines.removeFirst();
		}
		if (loggingEvent.getLevel().isGreaterOrEqual(Level.WARN) && IGNORED_LOGGERS.stream().noneMatch(loggerName::startsWith)) {
			patterns.merge(LogPattern.of(message), 1, Integer::sum);
		}
	}

	private static String describeThrowable(ILoggingEvent loggingEvent) {
		return loggingEvent.getThrowableProxy() == null ? ""
				: String.format(" (%s: %s)", loggingEvent.getThrowableProxy().getClassName(), loggingEvent.getThrowableProxy().getMessage());
	}

}
