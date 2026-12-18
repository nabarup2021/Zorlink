package com.zorlink.logging;

import java.util.regex.Pattern;

final class Redactor {

    private static final Pattern SECRET = Pattern.compile(
        "(?i)(authorization|password|passwd|refresh_?token|access_?token|po_?token|api_?key|secret|sp_?dc|cookie)([\"'=:\\s]+)([^\\s\"',}&]+)"
    );
    private static final Pattern BEARER = Pattern.compile("(?i)(bearer\\s+)[A-Za-z0-9._\\-]+");
    private static final Pattern GOOGLE_TOKEN = Pattern.compile("1//[A-Za-z0-9_\\-]{20,}");
    private static final Pattern WEBHOOK = Pattern.compile("https://(?:discord|discordapp)\\.com/api/webhooks/[0-9]+/[A-Za-z0-9_\\-]+");

    private Redactor() {
    }

    static String clean(String input) {
        if (input == null) {
            return "";
        }
        String out = WEBHOOK.matcher(input).replaceAll("[webhook]");
        out = GOOGLE_TOKEN.matcher(out).replaceAll("[token]");
        out = BEARER.matcher(out).replaceAll("$1[token]");
        out = SECRET.matcher(out).replaceAll("$1$2[hidden]");
        return out;
    }

    static String clip(String input, int max) {
        if (input == null) {
            return "";
        }
        if (input.length() <= max) {
            return input;
        }
        return input.substring(0, Math.max(0, max - 3)) + "...";
    }
}
