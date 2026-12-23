package dev.shootermode.survival.device.client;

import com.google.gson.JsonObject;
import dev.shootermode.net.Net;
import dev.shootermode.survival.device.SurvivalDevices;
import dev.shootermode.survival.SurvivalScope;
import net.minecraft.world.level.GameType;
import java.util.UUID;
import net.minecraft.client.Minecraft;

/** A single screen's short-lived own-account value; never shared across sessions. */
final class PdaAccountSnapshot {
    private static final int POLL = 40;
    private static final int TTL = 100;
    private Object connection, player, level;
    private String pending;
    private Integer balance;
    private int tick, nextPoll, expires;

    void reset() {
        connection = player = level = null;
        pending = null;
        balance = null;
        tick = nextPoll = expires = 0;
    }

    private boolean held(Minecraft mc) {
        return mc != null && mc.m_91403_() != null && mc.f_91073_ != null
            && mc.f_91074_ != null && mc.f_91074_.m_6084_()
            && mc.f_91072_ != null && mc.f_91072_.m_105295_() == GameType.SURVIVAL
            && SurvivalScope.overworld(mc.f_91073_.m_46472_())
            && (SurvivalDevices.isAtlas(mc.f_91074_.m_21205_()) || SurvivalDevices.isAtlas(mc.f_91074_.m_21206_()));
    }

    private boolean same(Minecraft mc) {
        return held(mc) && connection == mc.m_91403_() && level == mc.f_91073_ && player == mc.f_91074_;
    }

    void update(Minecraft mc) {
        if (!held(mc)) { reset(); return; }
        if (!same(mc)) {
            reset();
            connection = mc.m_91403_();
            level = mc.f_91073_;
            player = mc.f_91074_;
        }
        tick++;
        if (tick >= expires) balance = null;
        if (tick >= nextPoll) {
            pending = UUID.randomUUID().toString();
            nextPoll = tick + POLL;
            JsonObject request = new JsonObject();
            request.addProperty("token", pending);
            Net.toServer("pdaAccount", request.toString());
        }
    }

    void receive(Minecraft mc, JsonObject reply) {
        if (!same(mc) || reply == null || pending == null) return;
        var token = reply.get("token");
        if (token == null || !token.isJsonPrimitive() || !token.getAsJsonPrimitive().isString()
            || !pending.equals(token.getAsString())) return;
        pending = null;
        balance = null;
        if (reply.size() != 2) return;
        var value = reply.get("balance");
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber()) return;
        try {
            int amount = value.getAsBigDecimal().intValueExact();
            if (amount >= 0 && amount <= 99999) {
                balance = amount;
                expires = tick + TTL;
            }
        } catch (NumberFormatException | ArithmeticException ex) {
            // Invalid response stays unknown.
        }
    }

    Integer value(Minecraft mc) {
        return same(mc) && tick < expires ? balance : null;
    }
}
