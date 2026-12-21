package dev.shootermode.survival.journal;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.shootermode.net.Net;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.concurrent.TimeUnit;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

final class PdaChatServer {
    private static final Map<ServerLevel, PdaChatRoom> ROOMS = new WeakHashMap<>();
    private static final Map<ServerPlayer, PdaChatServer.Requests> REQUESTS = new WeakHashMap<>();

    private static String string(JsonObject jsonObject, String string) {
        JsonElement jsonElement = jsonObject.get(string);
        return jsonElement != null && jsonElement.isJsonPrimitive() && jsonElement.getAsJsonPrimitive().isString() ? jsonElement.getAsString() : "";
    }

    private static long number(JsonObject jsonObject, String string) {
        try {
            JsonElement jsonElement = jsonObject.get(string);
            return jsonElement != null && jsonElement.isJsonPrimitive() && jsonElement.getAsJsonPrimitive().isNumber() ? jsonElement.getAsLong() : -1L;
        } catch (NumberFormatException numberFormatException) {
            return -1L;
        }
    }

    private static boolean limited(long l, long m, long n) {
        return m != Long.MIN_VALUE && l >= m && l - m < n;
    }

    private static boolean eligible(ServerPlayer serverPlayer) {
        return !serverPlayer.m_9232_() && ExplorationJournal.eligible(serverPlayer) && ExplorationJournal.heldPda(serverPlayer);
    }

    static boolean receive(ServerPlayer serverPlayer, JsonObject jsonObject) {
        String string = string(jsonObject, "a");
        boolean bl = string.equals("pdaChatRead");
        if (!bl && !string.equals("pdaChatSend")) {
            return false;
        } else {
            String string1 = string(jsonObject, "token");
            if (string1.length() != 36) {
                return true;
            } else {
                try {
                    UUID.fromString(string1);
                } catch (IllegalArgumentException illegalArgumentException) {
                    return true;
                }

                long l = number(jsonObject, "req");
                long m = number(jsonObject, "seen");
                if (l >= 0L && l <= 2147483647L) {
                    ServerLevel serverLevel = serverPlayer.m_284548_();
                    long n = serverLevel.m_46467_();
                    PdaChatServer.Requests requests = REQUESTS.computeIfAbsent(serverPlayer, serverPlayer1 -> new PdaChatServer.Requests());
                    if (bl) {
                        if (limited(n, requests.read, 12L)) {
                            return true;
                        }

                        requests.read = n;
                    } else {
                        if (limited(n, requests.send, 15L)) {
                            return true;
                        }

                        requests.send = n;
                    }

                    if (!eligible(serverPlayer)) {
                        reply(serverPlayer, string1, l, null, m, bl ? "read" : "error", "scope");
                        return true;
                    } else {
                        PdaChatRoom pdaChatRoom = ROOMS.computeIfAbsent(serverLevel, serverLevel1 -> new PdaChatRoom());
                        pdaChatRoom.prune(n);
                        if (bl) {
                            reply(serverPlayer, string1, l, pdaChatRoom, m, "read", "");
                            return true;
                        } else {
                            String string2 = PdaChatRoom.scrub(string(jsonObject, "text"));
                            if (!string2.isEmpty() && !requests.filtering) {
                                requests.filtering = true;
                                MinecraftServer minecraftServer = serverLevel.m_7654_();

                                try {
                                    serverPlayer.m_8967_()
                                        .m_6770_(string2)
                                        .orTimeout(6L, TimeUnit.SECONDS)
                                        .whenComplete((filteredText, throwable) -> minecraftServer.execute(() -> {
                                            requests.filtering = false;
                                            if (serverPlayer.m_284548_() == serverLevel && eligible(serverPlayer)) {
                                                String string5 = throwable == null && filteredText != null ? PdaChatRoom.scrub(filteredText.m_243113_()) : "";
                                                if (string5.isEmpty()) {
                                                    reply(serverPlayer, string1, l, pdaChatRoom, m, "error", "filtered");
                                                } else {
                                                    long s = serverLevel.m_46467_();
                                                    pdaChatRoom.prune(s);
                                                    pdaChatRoom.post(serverPlayer.m_20148_(), serverPlayer.m_36316_().getName(), string5, s);
                                                    reply(serverPlayer, string1, l, pdaChatRoom, m, "sent", "");
                                                }
                                            }
                                        }));
                                } catch (RuntimeException runtimeException) {
                                    requests.filtering = false;
                                    reply(serverPlayer, string1, l, pdaChatRoom, m, "error", "filtered");
                                }

                                return true;
                            } else {
                                reply(serverPlayer, string1, l, pdaChatRoom, m, "error", string2.isEmpty() ? "invalid" : "busy");
                                return true;
                            }
                        }
                    }
                } else {
                    return true;
                }
            }
        }
    }

    private static void reply(ServerPlayer serverPlayer, String string, long l, PdaChatRoom pdaChatRoom, long m, String string1, String string2) {
        JsonObject jsonObject = new JsonObject();
        jsonObject.addProperty("pdaChat", string);
        jsonObject.addProperty("req", l);
        jsonObject.addProperty("kind", string1);
        jsonObject.addProperty("problem", string2);
        long n = pdaChatRoom == null ? -1L : pdaChatRoom.revision();
        jsonObject.addProperty("revision", n);
        if (pdaChatRoom != null && m != n) {
            jsonObject.add("messages", pdaChatRoom.snapshot());
        }

        Net.toPlayer(serverPlayer, "journal", jsonObject.toString());
    }

    static final class Requests {
        long read = Long.MIN_VALUE;
        long send = Long.MIN_VALUE;
        boolean filtering;
    }
}
