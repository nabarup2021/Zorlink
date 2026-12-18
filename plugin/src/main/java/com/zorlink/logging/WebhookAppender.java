package com.zorlink.logging;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.classic.spi.IThrowableProxy;
import ch.qos.logback.classic.spi.ThrowableProxyUtil;
import ch.qos.logback.core.AppenderBase;

import java.util.List;
import java.util.function.Consumer;

final class WebhookAppender extends AppenderBase<ILoggingEvent> {

    private static final String SENDER_THREAD = "zorlink-webhook";

    private final ZorlinkWebhookConfig config;
    private final Consumer<LogRecord> sink;
    private final Level minLevel;

    WebhookAppender(ZorlinkWebhookConfig config, Consumer<LogRecord> sink) {
        this.config = config;
        this.sink = sink;
        this.minLevel = Level.toLevel(config.getMinLevel(), Level.WARN);
        setName("zorlink-webhook-appender");
    }

    @Override
    protected void append(ILoggingEvent event) {
        if (!event.getLevel().isGreaterOrEqual(minLevel)) {
            return;
        }
        String thread = event.getThreadName();
        if (thread != null && thread.startsWith(SENDER_THREAD)) {
            return;
        }
        String logger = event.getLoggerName();
        if (matches(config.getIgnoreLoggers(), logger)) {
            return;
        }
        List<String> only = config.getOnlyLoggers();
        if (only != null && !only.isEmpty() && !matches(only, logger)) {
            return;
        }

        String rootCause = "";
        String stack = "";
        IThrowableProxy proxy = event.getThrowableProxy();
        if (proxy != null) {
            IThrowableProxy root = proxy;
            while (root.getCause() != null) {
                root = root.getCause();
            }
            rootCause = root.getClassName() + ": " + String.valueOf(root.getMessage());
            stack = ThrowableProxyUtil.asString(proxy);
        }

        sink.accept(new LogRecord(
            event.getLevel().toString(),
            logger,
            thread,
            event.getFormattedMessage(),
            rootCause,
            stack,
            event.getTimeStamp()
        ));
    }

    private static boolean matches(List<String> prefixes, String logger) {
        if (prefixes == null || logger == null) {
            return false;
        }
        for (String prefix : prefixes) {
            if (prefix != null && !prefix.isBlank() && logger.startsWith(prefix)) {
                return true;
            }
        }
        return false;
    }
}
