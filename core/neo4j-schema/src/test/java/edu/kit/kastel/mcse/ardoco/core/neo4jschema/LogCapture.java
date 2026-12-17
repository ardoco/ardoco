/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.neo4jschema;

import java.util.List;

import org.jspecify.annotations.Nullable;
import org.slf4j.LoggerFactory;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;

/**
 * Collects the log events of one logback logger while an action runs. The appender is removed afterwards, and a level set for the capture is
 * restored.
 */
final class LogCapture {

    private static final String CYPHER_LOGGER = "org.springframework.data.neo4j.cypher";

    private LogCapture() {
        throw new IllegalAccessError();
    }

    /**
     * Runs the action and returns the events the logger received, at the logger's configured level.
     *
     * @param loggerName the name of the logger
     * @param action     the action to run
     * @return the events in the order they were logged
     */
    static List<ILoggingEvent> events(String loggerName, Runnable action) {
        return capture(loggerName, null, action);
    }

    /**
     * Runs the action with the logger set to {@code DEBUG} and returns the events the logger received.
     *
     * @param loggerName the name of the logger
     * @param action     the action to run
     * @return the events in the order they were logged
     */
    static List<ILoggingEvent> debugEvents(String loggerName, Runnable action) {
        return capture(loggerName, Level.DEBUG, action);
    }

    /**
     * Runs the action and returns the Cypher statements Spring Data Neo4j logged at {@code DEBUG}.
     *
     * @param action the action to run
     * @return the logged statements in the order they ran
     */
    static List<String> cypherStatements(Runnable action) {
        return debugEvents(CYPHER_LOGGER, action).stream().filter(event -> event.getLevel() == Level.DEBUG).map(ILoggingEvent::getFormattedMessage).toList();
    }

    private static List<ILoggingEvent> capture(String loggerName, @Nullable Level level, Runnable action) {
        Logger logger = (Logger) LoggerFactory.getLogger(loggerName);
        Level previousLevel = logger.getLevel();
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        if (level != null) {
            logger.setLevel(level);
        }
        try {
            action.run();
        } finally {
            if (level != null) {
                logger.setLevel(previousLevel);
            }
            logger.detachAppender(appender);
        }
        return appender.list;
    }
}
