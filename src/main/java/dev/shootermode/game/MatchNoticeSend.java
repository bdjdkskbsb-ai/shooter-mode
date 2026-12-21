package dev.shootermode.game;

import com.google.gson.JsonObject;
import dev.shootermode.net.Net;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

final class MatchNoticeSend {
    private MatchNoticeSend() {
    }

    static String clean(String string) {
        if (string != null && !string.isEmpty()) {
            StringBuilder stringBuilder = new StringBuilder(Math.min(string.length(), 160));
            int i = 0;

            while (i < string.length() && stringBuilder.length() < 160) {
                int j = string.codePointAt(i);
                i += Character.charCount(j);
                if (!Character.isISOControl(j) && !Character.isWhitespace(j)) {
                    if (Character.getType(j) != 16 && j != 167 && stringBuilder.length() + Character.charCount(j) <= 160) {
                        stringBuilder.appendCodePoint(j);
                    }
                } else if (stringBuilder.length() > 0 && stringBuilder.charAt(stringBuilder.length() - 1) != ' ') {
                    stringBuilder.append(' ');
                }
            }

            return stringBuilder.toString().strip();
        } else {
            return "";
        }
    }

    static void send(ServerPlayer serverPlayer, Component component, Component component1) {
        send(serverPlayer, component, component1, false);
    }

    static void sendEnding(ServerPlayer serverPlayer, Component component, Component component1) {
        send(serverPlayer, component, component1, true);
    }

    private static void send(ServerPlayer serverPlayer, Component component, Component component1, boolean bl) {
        if (serverPlayer != null && component != null) {
            String string = clean(component.getString());
            if (!string.isEmpty()) {
                JsonObject jsonObject = new JsonObject();
                jsonObject.addProperty("title", string);
                jsonObject.addProperty("subtitle", component1 == null ? "" : clean(component1.getString()));
                jsonObject.addProperty("ending", bl);
                Net.toPlayer(serverPlayer, "matchNotice", jsonObject.toString());
            }
        }
    }
}
