package com.zorlink.youtube.oauth;

import com.sedmelluq.discord.lavaplayer.tools.DataFormatTools;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.concurrent.TimeUnit;

public class OauthToken {

    private final OauthClient clientType;

    private final String refreshToken;

    private String tokenType;

    private String accessToken;

    private long expiresMsTimestamp;

    public OauthToken(@NotNull final OauthClient clientType, @NotNull final String refreshToken) {

        if (clientType == null) {
            throw new IllegalArgumentException("clientType may not be null!");
        }

        if (DataFormatTools.isNullOrEmpty(refreshToken)) {
            throw new IllegalArgumentException("refreshToken may not be null or empty!");
        }

        this.clientType = clientType;
        this.refreshToken = refreshToken;
    }

    @NotNull
    public OauthClient getClientType() {
        return clientType;
    }

    @NotNull
    public String getRefreshToken() {
        return refreshToken;
    }

    @Nullable
    public String getTokenType() {
        return tokenType;
    }

    @Nullable
    public String getAccessToken() {
        return accessToken;
    }

    public long getExpiresMsTimestamp() {
        return expiresMsTimestamp;
    }

    public boolean shouldRefresh() {

        return System.currentTimeMillis() >= expiresMsTimestamp;
    }

    public boolean isValid() {
        return !DataFormatTools.isNullOrEmpty(accessToken) && !DataFormatTools.isNullOrEmpty(tokenType) && !shouldRefresh();
    }

    void setAccessToken(String accessToken, String tokenType, long expiresMsTimestamp) {
        this.accessToken = accessToken;
        this.tokenType = tokenType;
        this.expiresMsTimestamp = expiresMsTimestamp;
    }

    void deferTokenRefresh() {
        this.expiresMsTimestamp = System.currentTimeMillis() + TimeUnit.SECONDS.toMillis(15);
    }
}
