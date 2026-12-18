package com.zorlink.youtube.clients;

import com.sedmelluq.discord.lavaplayer.tools.io.HttpInterface;
import com.zorlink.youtube.clients.skeleton.MusicClient;
import org.jetbrains.annotations.NotNull;

public class Music extends MusicClient {
    public static ClientConfig BASE_CONFIG = new ClientConfig()
        .withClientName("WEB_REMIX")
        .withClientField("clientVersion", "1.20240724.00.00");

    protected ClientOptions options;

    public Music() {
        this(ClientOptions.DEFAULT);
    }

    public Music(@NotNull ClientOptions options) {
        this.options = options;
    }

    @Override
    @NotNull
    public ClientConfig getBaseClientConfig(@NotNull HttpInterface httpInterface) {
        return BASE_CONFIG.copy();
    }

    @Override
    @NotNull
    public String getPlayerParams() {

        throw new UnsupportedOperationException();
    }

    @Override
    @NotNull
    public ClientOptions getOptions() {
        return this.options;
    }

    @Override
    @NotNull
    public String getIdentifier() {
        return BASE_CONFIG.getName();
    }
}
