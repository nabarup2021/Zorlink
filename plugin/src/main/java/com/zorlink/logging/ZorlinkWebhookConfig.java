package com.zorlink.logging;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@ConfigurationProperties(prefix = "plugins.zorlink.webhook")
@Component
public class ZorlinkWebhookConfig {

    private boolean enabled = false;
    private String url = "";
    private String username = "ZORLINK";
    private String avatarUrl = "";
    private String minLevel = "WARN";
    private boolean startupEmbed = true;
    private int flushIntervalMs = 3000;
    private int dedupeWindowSec = 60;
    private int maxStackChars = 900;
    private int maxQueue = 500;
    private List<String> ignoreLoggers = new ArrayList<>(List.of(
        "org.springframework",
        "io.undertow",
        "org.xnio",
        "com.zorlink.logging"
    ));
    private List<String> onlyLoggers = new ArrayList<>();

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public String getUrl() {
        return url;
    }

    public void setUrl(String url) {
        this.url = url == null ? "" : url.trim();
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getAvatarUrl() {
        return avatarUrl;
    }

    public void setAvatarUrl(String avatarUrl) {
        this.avatarUrl = avatarUrl;
    }

    public String getMinLevel() {
        return minLevel;
    }

    public void setMinLevel(String minLevel) {
        this.minLevel = minLevel;
    }

    public boolean isStartupEmbed() {
        return startupEmbed;
    }

    public void setStartupEmbed(boolean startupEmbed) {
        this.startupEmbed = startupEmbed;
    }

    public int getFlushIntervalMs() {
        return flushIntervalMs;
    }

    public void setFlushIntervalMs(int flushIntervalMs) {
        this.flushIntervalMs = flushIntervalMs;
    }

    public int getDedupeWindowSec() {
        return dedupeWindowSec;
    }

    public void setDedupeWindowSec(int dedupeWindowSec) {
        this.dedupeWindowSec = dedupeWindowSec;
    }

    public int getMaxStackChars() {
        return maxStackChars;
    }

    public void setMaxStackChars(int maxStackChars) {
        this.maxStackChars = maxStackChars;
    }

    public int getMaxQueue() {
        return maxQueue;
    }

    public void setMaxQueue(int maxQueue) {
        this.maxQueue = maxQueue;
    }

    public List<String> getIgnoreLoggers() {
        return ignoreLoggers;
    }

    public void setIgnoreLoggers(List<String> ignoreLoggers) {
        this.ignoreLoggers = ignoreLoggers;
    }

    public List<String> getOnlyLoggers() {
        return onlyLoggers;
    }

    public void setOnlyLoggers(List<String> onlyLoggers) {
        this.onlyLoggers = onlyLoggers;
    }
}
