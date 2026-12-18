package com.zorlink.youtube.clients;

import com.zorlink.youtube.clients.skeleton.NonMusicClientWithThumbnail;
import org.jetbrains.annotations.NotNull;

public class WebEmbeddedWithThumbnail extends WebEmbedded implements NonMusicClientWithThumbnail {
    public WebEmbeddedWithThumbnail() {
        super();
    }

    public WebEmbeddedWithThumbnail(@NotNull ClientOptions options) {
        super(options);
    }
}
