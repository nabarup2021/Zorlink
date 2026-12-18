package com.zorlink.youtube.cipher;

import org.jetbrains.annotations.NotNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.script.Invocable;
import javax.script.ScriptEngine;
import javax.script.ScriptException;

public class SignatureCipher {
    private static final Logger log = LoggerFactory.getLogger(SignatureCipher.class);

    public final String timestamp;
    public final String globalVars;
    public final String sigActions;
    public final String sigFunction;
    public final String nFunction;
    public final String rawScript;

    public SignatureCipher(@NotNull String timestamp,
                           @NotNull String globalVars,
                           @NotNull String sigActions,
                           @NotNull String sigFunction,
                           @NotNull String nFunction,
                           @NotNull String rawScript) {
        this.timestamp = timestamp;
        this.globalVars = globalVars;
        this.sigActions = sigActions;
        this.sigFunction = sigFunction;
        this.nFunction = nFunction;
        this.rawScript = rawScript;
    }

    public String apply(@NotNull String text,
                        @NotNull ScriptEngine scriptEngine) throws ScriptException, NoSuchMethodException {
        String transformed;

        scriptEngine.eval(globalVars + ";" + sigActions + ";decrypt_sig=" + sigFunction);
        transformed = (String) ((Invocable) scriptEngine).invokeFunction("decrypt_sig", text);
        return transformed;
    }

    public String transform(@NotNull String text, @NotNull ScriptEngine scriptEngine)
        throws ScriptException, NoSuchMethodException {
        String transformed;

        scriptEngine.eval(globalVars + ";decrypt_nsig=" + nFunction);
        transformed = (String) ((Invocable) scriptEngine).invokeFunction("decrypt_nsig", text);

        return transformed;
    }

}
