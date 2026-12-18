package com.zorlink.youtube.clients;

import com.zorlink.youtube.clients.skeleton.NonMusicClientWithThumbnail;
import org.jetbrains.annotations.NotNull;

public class AndroidMusicWithThumbnail extends AndroidMusic implements NonMusicClientWithThumbnail {
    public AndroidMusicWithThumbnail() {
        super();
    }

    public AndroidMusicWithThumbnail(@NotNull ClientOptions options) {
        super(options);
    }
}
