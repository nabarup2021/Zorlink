package com.zorlink.youtube.clients;

import com.zorlink.youtube.clients.skeleton.NonMusicClientWithThumbnail;
import org.jetbrains.annotations.NotNull;

public class MWebWithThumbnail extends MWeb implements NonMusicClientWithThumbnail {
    public MWebWithThumbnail() {
        super();
    }

    public MWebWithThumbnail(@NotNull ClientOptions options) {
        super(options);
    }
}
