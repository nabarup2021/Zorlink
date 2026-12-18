package com.zorlink.youtube.clients;

import com.zorlink.youtube.clients.skeleton.NonMusicClientWithThumbnail;
import org.jetbrains.annotations.NotNull;

public class WebWithThumbnail extends Web implements NonMusicClientWithThumbnail {
    public WebWithThumbnail() {
        super();
    }

    public WebWithThumbnail(@NotNull ClientOptions options) {
        super(options);
    }
}
