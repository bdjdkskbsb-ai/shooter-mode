package dev.shootermode.client;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

public final class MatchNotice {
    private static volatile MatchNotice.Snapshot latest;
    private static final long TTL_NS = 2500000000L;

    private MatchNotice() {
    }

    public static MatchNotice.Snapshot snapshot() {
        MatchNotice.Snapshot snapshot = latest;
        if (snapshot == null) {
            return null;
        } else {
            long l = System.nanoTime() - snapshot.receivedAtNanos();
            return l >= 0L && l < (snapshot.ending() ? 12000000000L : 2500000000L) ? snapshot : null;
        }
    }

    public static boolean fresh() {
        return snapshot() != null;
    }

    public static String title() {
        MatchNotice.Snapshot snapshot = snapshot();
        return snapshot == null ? "" : snapshot.title();
    }

    public static String subtitle() {
        MatchNotice.Snapshot snapshot = snapshot();
        return snapshot == null ? "" : snapshot.subtitle();
    }

    static void clear() {
        latest = null;
    }

    private static String text(JsonObject jsonObject, String string) {
        JsonElement jsonElement = jsonObject.get(string);
        if (jsonElement != null && jsonElement.isJsonPrimitive() && jsonElement.getAsJsonPrimitive().isString()) {
            String string1 = jsonElement.getAsString();
            if (string1.length() > 160) {
                return "";
            } else {
                StringBuilder stringBuilder = new StringBuilder(string1.length());
                string1.codePoints().forEach(i -> {
                    if (Character.isWhitespace(i) || Character.isISOControl(i)) {
                        stringBuilder.append(' ');
                    } else if (i != 167 && Character.getType(i) != 16) {
                        stringBuilder.appendCodePoint(i);
                    }
                });
                return stringBuilder.toString().strip();
            }
        } else {
            return "";
        }
    }

    static boolean receive(String string, String string1) {
        if (!"matchNotice".equals(string)) {
            return false;
        } else if (string1 != null && string1.length() <= 2400) {
            try {
                JsonObject jsonObject = JsonParser.parseString(string1).getAsJsonObject();
                String string2 = text(jsonObject, "title");
                if (!string2.isEmpty()) {
                    JsonElement jsonElement = jsonObject.get("ending");
                    boolean bl = jsonElement != null
                        && jsonElement.isJsonPrimitive()
                        && jsonElement.getAsJsonPrimitive().isBoolean()
                        && jsonElement.getAsBoolean();
                    latest = new MatchNotice.Snapshot(string2, text(jsonObject, "subtitle"), System.nanoTime(), bl);
                }
            } catch (RuntimeException runtimeException) {
            }

            return true;
        } else {
            return true;
        }
    }

    public record Snapshot(String title, String subtitle, long receivedAtNanos, boolean ending) {
    }
}
