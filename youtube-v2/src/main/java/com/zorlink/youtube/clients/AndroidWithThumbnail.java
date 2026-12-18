package com.zorlink.youtube.clients;

import com.zorlink.youtube.clients.skeleton.NonMusicClientWithThumbnail;
import org.jetbrains.annotations.NotNull;

public class AndroidWithThumbnail extends Android implements NonMusicClientWithThumbnail {
    public AndroidWithThumbnail() {
        super();
    }

    public AndroidWithThumbnail(@NotNull ClientOptions options) {
        super(options);
    }
}
