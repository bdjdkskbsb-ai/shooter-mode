package dev.shootermode.survival.journal;

import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import dev.shootermode.net.Net;
import dev.shootermode.survival.FieldIncome;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerPlayer;

/** Read-only, sender-scoped account snapshot. Independent of journal/quote state. */
public final class PdaAccountServer {
    private static final long MIN_INTERVAL = 10L;
    private static final WeakHashMap<ServerPlayer, Long> LAST = new WeakHashMap<>();

    private PdaAccountServer() {}

    public static void receive(ServerPlayer player, JsonObject request) {
        if (player == null || request == null || request.size() != 1) return;
        var element = request.get("token");
        if (element == null || !element.isJsonPrimitive() || !element.getAsJsonPrimitive().isString()) return;
        String token = element.getAsString();
        if (token.length() != 36) return;
        try {
            if (!UUID.fromString(token).toString().equals(token)) return;
        } catch (IllegalArgumentException ex) {
            return;
        }

        long now = player.m_284548_().m_46467_();
        Long last = LAST.get(player);
        if (last != null && now >= last && now - last < MIN_INTERVAL) return;
        LAST.put(player, now);

        JsonObject reply = new JsonObject();
        reply.addProperty("token", token);
        if (FieldIncome.allowed(player) && ExplorationJournal.eligible(player) && ExplorationJournal.heldPda(player)) {
            reply.addProperty("balance", FieldIncome.balance(player));
        } else {
            reply.add("balance", JsonNull.INSTANCE);
        }
        Net.toPlayer(player, "pdaAccount", reply.toString());
    }
}
