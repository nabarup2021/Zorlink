package com.zorlink.youtube.plugin;

public class RemotePotConfig {
    private String url;
    private String password;
    private int refreshMarginPercent = 80;
    private int minRefreshSeconds = 60;
    private int retrySeconds = 60;
    private int timeoutSeconds = 30;

    public String getUrl() {
        return url;
    }

    public void setUrl(String url) {
        this.url = url == null ? null : url.trim().replaceAll("/+$", "");
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public void setPass(String pass) {
        this.password = pass;
    }

    public int getRefreshMarginPercent() {
        return refreshMarginPercent;
    }

    public void setRefreshMarginPercent(int refreshMarginPercent) {
        this.refreshMarginPercent = Math.min(95, Math.max(10, refreshMarginPercent));
    }

    public int getMinRefreshSeconds() {
        return minRefreshSeconds;
    }

    public void setMinRefreshSeconds(int minRefreshSeconds) {
        this.minRefreshSeconds = Math.max(10, minRefreshSeconds);
    }

    public int getRetrySeconds() {
        return retrySeconds;
    }

    public void setRetrySeconds(int retrySeconds) {
        this.retrySeconds = Math.max(10, retrySeconds);
    }

    public int getTimeoutSeconds() {
        return timeoutSeconds;
    }

    public void setTimeoutSeconds(int timeoutSeconds) {
        this.timeoutSeconds = Math.max(5, timeoutSeconds);
    }
}
