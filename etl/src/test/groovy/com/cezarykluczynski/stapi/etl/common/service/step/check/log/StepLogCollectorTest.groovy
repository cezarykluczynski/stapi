package com.cezarykluczynski.stapi.etl.common.service.step.check.log

import ch.qos.logback.classic.Level
import ch.qos.logback.classic.Logger
import ch.qos.logback.classic.LoggerContext
import ch.qos.logback.classic.spi.ILoggingEvent
import ch.qos.logback.classic.spi.LoggingEvent
import com.cezarykluczynski.stapi.etl.common.service.step.check.StepCheckProperties
import org.slf4j.LoggerFactory
import spock.lang.Specification

import java.time.Instant

class StepLogCollectorTest extends Specification {

	StepLogCollector stepLogCollector = new StepLogCollector(new StepCheckProperties(enabled: true))

	void "keeps lines from INFO up, and counts warnings and errors"() {
		when:
		stepLogCollector.collect(event(Level.DEBUG, 'com.A', 'debug'))
		stepLogCollector.collect(event(Level.INFO, 'com.A', 'Read 5 pages'))
		stepLogCollector.collect(event(Level.WARN, 'com.A', 'No page "B"'))
		stepLogCollector.collect(event(Level.WARN, 'com.A', 'No page "C"'))
		stepLogCollector.collect(event(Level.ERROR, 'com.A', 'Failed', new IllegalStateException('reason')))
		stepLogCollector.collect(event(Level.WARN, 'com.cezarykluczynski.stapi.etl.common.service.step.check.StepCheckExecutor', 'Not checked'))

		then:
		stepLogCollector.lines == [
				'2026-12-25T10:00:00Z INFO A: Read 5 pages',
				'2026-12-25T10:00:00Z WARN A: No page "B"',
				'2026-12-25T10:00:00Z WARN A: No page "C"',
				'2026-12-25T10:00:00Z ERROR A: Failed (java.lang.IllegalStateException: reason)',
				'2026-12-25T10:00:00Z WARN StepCheckExecutor: Not checked'
		]
		stepLogCollector.patterns == ['WARN A: No page #': 2, 'ERROR A: Failed (java.lang.IllegalStateException: reason)': 1]

		when:
		stepLogCollector.reset()

		then:
		stepLogCollector.patterns == [:]
		stepLogCollector.lines.size() == 5
	}

	void "ignores warnings about cookies"() {
		when:
		stepLogCollector.collect(event(Level.WARN, 'org.apache.http.client.protocol.ResponseProcessCookies', 'Invalid cookie header'))

		then:
		stepLogCollector.lines == []
		stepLogCollector.patterns == [:]
	}

	void "collects each message once when enabled, also from loggers that are not additive"() {
		given:
		LoggerContext loggerContext = (LoggerContext) LoggerFactory.ILoggerFactory
		Logger separateLogger = loggerContext.getLogger('com.separate')
		separateLogger.additive = false
		Map<Logger, List> appenders = loggerContext.loggerList.collectEntries { [it, it.iteratorForAppenders().toList()] }

		when:
		new StepLogCollector(new StepCheckProperties()).afterPropertiesSet()

		then:
		appenders.every { Logger logger, List existingAppenders -> logger.iteratorForAppenders().toList() == existingAppenders }

		when:
		stepLogCollector.afterPropertiesSet()
		LoggerFactory.getLogger('com.A').error('Collected')
		LoggerFactory.getLogger('com.separate.B').error('Collected')

		then:
		stepLogCollector.patterns == ['ERROR A: Collected': 1, 'ERROR B: Collected': 1]

		cleanup:
		separateLogger.additive = true
		appenders.each { Logger logger, List existingAppenders ->
			(logger.iteratorForAppenders().toList() - existingAppenders).each { logger.detachAppender(it) }
		}
	}

	private static ILoggingEvent event(Level level, String loggerName, String message, Throwable throwable = null) {
		Logger logger = ((LoggerContext) LoggerFactory.ILoggerFactory).getLogger(loggerName)
		LoggingEvent loggingEvent = new LoggingEvent('', logger, level, message, throwable, null)
		loggingEvent.instant = Instant.parse('2026-12-25T10:00:00Z')
		loggingEvent
	}

}
