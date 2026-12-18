package com.zorlink.youtube;

import org.jetbrains.annotations.NotNull;

public class CannotBeLoaded extends Throwable {

    public CannotBeLoaded(@NotNull Throwable original) {
        super("The URL could not be loaded.", original, false, false);
    }
}
