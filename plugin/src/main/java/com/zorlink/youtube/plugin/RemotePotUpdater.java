package com.zorlink.youtube.plugin;

import com.grack.nanojson.JsonObject;
import com.grack.nanojson.JsonParser;
import com.zorlink.youtube.YoutubeSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class RemotePotUpdater {
    private static final Logger log = LoggerFactory.getLogger(RemotePotUpdater.class);

    private final RemotePotConfig config;
    private final HttpClient client;
    private final ScheduledExecutorService scheduler;
    private int failures;

    public RemotePotUpdater(RemotePotConfig config) {
        this.config = config;
        this.client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
        this.scheduler = Executors.newSingleThreadScheduledExecutor(runnable -> {
            Thread thread = new Thread(runnable, "zorlink-remote-pot");
            thread.setDaemon(true);
            return thread;
        });
    }

    public void start() {
        scheduler.execute(this::cycle);
    }

    private void cycle() {
        long nextDelay;
        try {
            nextDelay = refresh();
            failures = 0;
        } catch (Exception e) {
            failures++;
            nextDelay = Math.min(600L, (long) config.getRetrySeconds() * Math.min(failures, 10));
            log.warn("Remote pot refresh failed (attempt {}): {}", failures, e.getMessage());
        }
        scheduler.schedule(this::cycle, nextDelay, TimeUnit.SECONDS);
    }

    private long refresh() throws Exception {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(config.getUrl() + "/generate"))
            .timeout(Duration.ofSeconds(config.getTimeoutSeconds()))
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString("{}"));

        if (config.getPassword() != null && !config.getPassword().isEmpty()) {
            request.header("Authorization", config.getPassword());
        }

        HttpResponse<String> response = client.send(request.build(), HttpResponse.BodyHandlers.ofString());

        if (response.statusCode() != 200) {
            throw new IllegalStateException("pot server returned status " + response.statusCode());
        }

        JsonObject json = JsonParser.object().from(response.body());
        String poToken = json.getString("poToken");
        String visitorData = json.getString("contentBinding", json.getString("visitorData"));

        if (poToken == null || poToken.isEmpty() || visitorData == null || visitorData.isEmpty()) {
            throw new IllegalStateException("pot server response is missing poToken or contentBinding");
        }

        YoutubeSource.setPoTokenAndVisitorData(poToken, visitorData);

        long ttl = json.getLong("ttl", 0L);
        long delay = ttl > 0 ? ttl * config.getRefreshMarginPercent() / 100 : config.getMinRefreshSeconds() * 5L;
        delay = Math.max(config.getMinRefreshSeconds(), delay);
        log.info("Remote pot applied, next refresh in {}s", delay);
        return delay;
    }
}
