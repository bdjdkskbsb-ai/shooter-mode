package dev.shootermode.survival.journal;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.util.ArrayDeque;
import java.util.UUID;

public final class PdaChatRoom {
    public static final int LIMIT = 160;
    public static final int HISTORY = 32;
    private static final long MAX_AGE = 24000L;
    private final ArrayDeque<PdaChatRoom.Message> lines = new ArrayDeque<>();
    private long revision;

    public static String scrub(String string) {
        if (string != null && string.length() <= 320) {
            StringBuilder stringBuilder = new StringBuilder();
            string.codePoints().forEach(i -> {
                int j = Character.getType(i);
                if (!Character.isISOControl(i) && j != 16 && j != 19 && j != 13 && j != 14 && i != 167) {
                    stringBuilder.appendCodePoint(i);
                }
            });
            String string1 = stringBuilder.toString().strip();
            return !string1.isEmpty() && !string1.startsWith("/") && string1.length() <= 160 ? string1 : "";
        } else {
            return "";
        }
    }

    void prune(long l) {
        while (!this.lines.isEmpty() && l - this.lines.peekFirst().time() > 24000L) {
            this.lines.removeFirst();
            this.revision++;
        }
    }

    void post(UUID uUID, String string, String string1, long l) {
        if (this.lines.size() == 32) {
            this.lines.removeFirst();
        }

        this.lines.addLast(new PdaChatRoom.Message(uUID, string, string1, l));
        this.revision++;
    }

    long revision() {
        return this.revision;
    }

    JsonArray snapshot() {
        JsonArray jsonArray = new JsonArray();

        for (PdaChatRoom.Message message : this.lines) {
            JsonObject jsonObject = new JsonObject();
            jsonObject.addProperty("uuid", message.from().toString());
            jsonObject.addProperty("name", message.name());
            jsonObject.addProperty("text", message.text());
            jsonArray.add(jsonObject);
        }

        return jsonArray;
    }

    record Message(UUID from, String name, String text, long time) {
    }
}
