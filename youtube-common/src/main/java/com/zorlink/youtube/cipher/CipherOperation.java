package com.zorlink.youtube.cipher;

import org.jetbrains.annotations.NotNull;

public class CipherOperation {

    public final CipherOperationType type;

    public final int parameter;

    public CipherOperation(@NotNull CipherOperationType type, int parameter) {
        this.type = type;
        this.parameter = parameter;
    }
}
