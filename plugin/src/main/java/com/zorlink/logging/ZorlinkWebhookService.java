package com.zorlink.logging;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.LoggerContext;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.slf4j.ILoggerFactory;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.net.InetAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

@Service
public class ZorlinkWebhookService {

    private static final int COLOR_ERROR = 0xFF0000;
    private static final int COLOR_NORMAL = 0xFFFFFF;
    private static final int MAX_EMBEDS_PER_MESSAGE = 10;
    private static final String FOOTER = "ZORLINK \u2022 ZorveX Development\u2122";

    private final ZorlinkWebhookConfig config;
    private final ObjectMapper mapper = new ObjectMapper();
    private final Object lock = new Object();
    private final Map<String, LogRecord> pending = new LinkedHashMap<>();
    private final Map<String, Long> lastSent = new HashMap<>();
    private final Map<String, Integer> suppressed = new HashMap<>();

    private HttpClient client;
    private ScheduledExecutorService scheduler;
    private WebhookAppender appender;
    private Logger rootLogger;
    private volatile boolean active;

    public ZorlinkWebhookService(ZorlinkWebhookConfig config) {
        this.config = config;
    }

    @PostConstruct
    public void start() {
        if (!config.isEnabled() || config.getUrl().isBlank()) {
            return;
        }
        if (!isValidWebhookUrl(config.getUrl())) {
            System.err.println("[ZORLINK] webhook url rejected, it must be a https discord webhook url");
            return;
        }

        ILoggerFactory factory = LoggerFactory.getILoggerFactory();
        if (!(factory instanceof LoggerContext context)) {
            System.err.println("[ZORLINK] logback not found, webhook logging disabled");
            return;
        }

        client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
        scheduler = Executors.newSingleThreadScheduledExecutor(runnable -> {
            Thread thread = new Thread(runnable, "zorlink-webhook");
            thread.setDaemon(true);
            return thread;
        });

        appender = new WebhookAppender(config, this::accept);
        appender.setContext(context);
        appender.start();
        rootLogger = context.getLogger(Logger.ROOT_LOGGER_NAME);
        rootLogger.addAppender(appender);
        active = true;

        int interval = Math.max(1000, config.getFlushIntervalMs());
        scheduler.scheduleWithFixedDelay(this::flushSafely, interval, interval, TimeUnit.MILLISECONDS);

        if (config.isStartupEmbed()) {
            info("ZORLINK online", "Webhook logging started.\nHost: " + hostName() + "\nJava: " + System.getProperty("java.version")
                + "\nMin level: " + config.getMinLevel());
        }
    }

    @PreDestroy
    public void stop() {
        if (!active) {
            return;
        }
        active = false;
        if (rootLogger != null && appender != null) {
            rootLogger.detachAppender(appender);
            appender.stop();
        }
        flushSafely();
        if (scheduler != null) {
            scheduler.shutdown();
        }
    }

    public void info(String title, String description) {
        if (!active) {
            return;
        }
        accept(new LogRecord("INFO", title, Thread.currentThread().getName(), description, "", "", System.currentTimeMillis()));
    }

    public void error(String title, String description, Throwable throwable) {
        if (!active) {
            return;
        }
        String root = "";
        String stack = "";
        if (throwable != null) {
            Throwable cause = throwable;
            while (cause.getCause() != null) {
                cause = cause.getCause();
            }
            root = cause.getClass().getName() + ": " + cause.getMessage();
            java.io.StringWriter writer = new java.io.StringWriter();
            throwable.printStackTrace(new java.io.PrintWriter(writer));
            stack = writer.toString();
        }
        accept(new LogRecord("ERROR", title, Thread.currentThread().getName(), description, root, stack, System.currentTimeMillis()));
    }

    private void accept(LogRecord record) {
        long now = System.currentTimeMillis();
        long window = Math.max(0, config.getDedupeWindowSec()) * 1000L;
        String key = record.key();
        synchronized (lock) {
            Long sentAt = lastSent.get(key);
            if (sentAt != null && now - sentAt < window) {
                suppressed.merge(key, 1, Integer::sum);
                return;
            }
            LogRecord existing = pending.get(key);
            if (existing != null) {
                existing.count++;
                return;
            }
            if (pending.size() >= Math.max(10, config.getMaxQueue())) {
                return;
            }
            pending.put(key, record);
        }
    }

    private void flushSafely() {
        try {
            flush();
        } catch (Exception e) {
            System.err.println("[ZORLINK] webhook flush failed: " + e.getMessage());
        }
    }

    private void flush() throws Exception {
        List<LogRecord> batch = new ArrayList<>();
        long now = System.currentTimeMillis();
        long window = Math.max(0, config.getDedupeWindowSec()) * 1000L;
        synchronized (lock) {
            Iterator<Map.Entry<String, LogRecord>> iterator = pending.entrySet().iterator();
            while (iterator.hasNext() && batch.size() < MAX_EMBEDS_PER_MESSAGE) {
                Map.Entry<String, LogRecord> entry = iterator.next();
                iterator.remove();
                LogRecord record = entry.getValue();
                Integer extra = suppressed.remove(entry.getKey());
                if (extra != null) {
                    record.count += extra;
                }
                lastSent.put(entry.getKey(), now);
                batch.add(record);
            }
            lastSent.values().removeIf(sentAt -> now - sentAt > window * 2 + 60000L);
        }
        if (batch.isEmpty()) {
            return;
        }
        send(buildPayload(batch));
    }

    private String buildPayload(List<LogRecord> batch) throws Exception {
        List<Map<String, Object>> embeds = new ArrayList<>();
        for (LogRecord record : batch) {
            embeds.add(buildEmbed(record));
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("username", config.getUsername());
        if (config.getAvatarUrl() != null && !config.getAvatarUrl().isBlank()) {
            body.put("avatar_url", config.getAvatarUrl());
        }
        body.put("allowed_mentions", Map.of("parse", List.of()));
        body.put("embeds", embeds);
        return mapper.writeValueAsString(body);
    }

    private Map<String, Object> buildEmbed(LogRecord record) {
        boolean error = record.isError();
        String badge = error ? "\uD83D\uDD34 ERROR" : "\u26AA " + record.level;

        Map<String, Object> embed = new LinkedHashMap<>();
        embed.put("title", Redactor.clip(badge + " \u2022 " + shortName(record.logger), 250));
        embed.put("color", error ? COLOR_ERROR : COLOR_NORMAL);

        StringBuilder description = new StringBuilder();
        description.append("```\n").append(Redactor.clip(Redactor.clean(record.message).replace("```", "'''"), 1500)).append("\n```");
        if (record.count > 1) {
            description.append("\n**x").append(record.count).append("**");
        }
        embed.put("description", description.toString());

        List<Map<String, Object>> fields = new ArrayList<>();
        if (!record.rootCause.isBlank()) {
            fields.add(field("Root cause", "```\n" + Redactor.clip(Redactor.clean(record.rootCause).replace("```", "'''"), 900) + "\n```", false));
        }
        fields.add(field("Logger", "`" + Redactor.clip(record.logger, 200) + "`", true));
        fields.add(field("Thread", "`" + Redactor.clip(String.valueOf(record.thread), 100) + "`", true));
        if (!record.stack.isBlank()) {
            int limit = Math.min(Math.max(200, config.getMaxStackChars()), 950);
            fields.add(field("Stack", "```java\n" + Redactor.clip(Redactor.clean(record.stack).replace("```", "'''"), limit) + "\n```", false));
        }
        embed.put("fields", fields);
        embed.put("footer", Map.of("text", FOOTER));
        embed.put("timestamp", Instant.ofEpochMilli(record.timestamp).toString());
        return embed;
    }

    private static Map<String, Object> field(String name, String value, boolean inline) {
        Map<String, Object> field = new LinkedHashMap<>();
        field.put("name", name);
        field.put("value", Redactor.clip(value, 1024));
        field.put("inline", inline);
        return field;
    }

    private void send(String json) throws Exception {
        for (int attempt = 0; attempt < 2; attempt++) {
            HttpRequest request = HttpRequest.newBuilder(URI.create(config.getUrl()))
                .timeout(Duration.ofSeconds(15))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json))
                .build();
            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
            int status = response.statusCode();
            if (status >= 200 && status < 300) {
                return;
            }
            if (status == 429) {
                long waitMs = response.headers().firstValue("Retry-After")
                    .map(value -> {
                        try {
                            return (long) (Double.parseDouble(value) * 1000);
                        } catch (NumberFormatException e) {
                            return 2000L;
                        }
                    })
                    .orElse(2000L);
                Thread.sleep(Math.min(waitMs, 10000L));
                continue;
            }
            System.err.println("[ZORLINK] webhook returned status " + status);
            return;
        }
    }

    private static boolean isValidWebhookUrl(String url) {
        return url.startsWith("https://discord.com/api/webhooks/")
            || url.startsWith("https://discordapp.com/api/webhooks/")
            || url.startsWith("https://canary.discord.com/api/webhooks/")
            || url.startsWith("https://ptb.discord.com/api/webhooks/");
    }

    private static String shortName(String logger) {
        if (logger == null) {
            return "unknown";
        }
        int index = logger.lastIndexOf('.');
        return index >= 0 && index < logger.length() - 1 ? logger.substring(index + 1) : logger;
    }

    private static String hostName() {
        try {
            return InetAddress.getLocalHost().getHostName();
        } catch (Exception e) {
            return "unknown";
        }
    }
}
