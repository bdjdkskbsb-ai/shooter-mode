package dev.shootermode.game;

import com.google.gson.JsonObject;
import dev.shootermode.net.Net;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

final class FieldNoticeServer {
    private static final int MAX_CHARS = 240;

    private FieldNoticeServer() {
    }

    static void success(ServerPlayer serverPlayer, Component component) {
        String string = component.getString();
        if (string != null && !string.isBlank()) {
            if (string.length() > 240) {
                int i = Character.isHighSurrogate(string.charAt(239)) ? 239 : 240;
                string = string.substring(0, i);
            }

            JsonObject jsonObject = new JsonObject();
            jsonObject.addProperty("text", string);
            jsonObject.addProperty("tone", "success");
            Net.toPlayer(serverPlayer, "fieldNotice", jsonObject.toString());
        }
    }

    static void successMessage(ServerPlayer serverPlayer, Component component, boolean bl) {
        if (bl) {
            serverPlayer.m_5661_(component, true);
        } else {
            success(serverPlayer, component);
        }
    }
}
