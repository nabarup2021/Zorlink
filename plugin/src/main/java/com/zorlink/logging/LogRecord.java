package com.zorlink.logging;

final class LogRecord {

    final String level;
    final String logger;
    final String thread;
    final String message;
    final String rootCause;
    final String stack;
    final long timestamp;
    int count = 1;

    LogRecord(String level, String logger, String thread, String message, String rootCause, String stack, long timestamp) {
        this.level = level;
        this.logger = logger;
        this.thread = thread;
        this.message = message;
        this.rootCause = rootCause;
        this.stack = stack;
        this.timestamp = timestamp;
    }

    boolean isError() {
        return "ERROR".equals(level);
    }

    String key() {
        String head = message == null ? "" : message.substring(0, Math.min(message.length(), 200));
        return level + "|" + logger + "|" + head;
    }
}
