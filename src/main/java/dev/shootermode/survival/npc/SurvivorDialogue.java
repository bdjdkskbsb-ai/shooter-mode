package dev.shootermode.survival.npc;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.shootermode.net.Net;
import dev.shootermode.survival.SurvivalEvents;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.TickEvent.Phase;
import net.minecraftforge.event.TickEvent.PlayerTickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent.PlayerChangedDimensionEvent;
import net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber.Bus;

@EventBusSubscriber(modid = "shootermode", bus = Bus.FORGE)
public final class SurvivorDialogue {
    static final Map<ServerPlayer, SurvivorDialogue.Session> OPEN = new WeakHashMap<>();
    private static final Map<ServerPlayer, String> PARENT = new HashMap<>();

    private SurvivorDialogue() {
    }

    static boolean eligible(ServerPlayer serverPlayer, SurvivorNpc survivorNpc) {
        return serverPlayer.m_6084_()
            && !serverPlayer.m_7500_()
            && !serverPlayer.m_5833_()
            && serverPlayer.f_20916_ == 0
            && survivorNpc.m_6084_()
            && survivorNpc.f_20916_ == 0
            && serverPlayer.m_9236_() == survivorNpc.m_9236_()
            && SurvivalEvents.activeIn(serverPlayer.m_284548_())
            && serverPlayer.m_20280_(survivorNpc) <= 25.0
            && serverPlayer.m_142582_(survivorNpc)
            && !survivorNpc.hostile()
            && !survivorNpc.mayAttackPlayer(serverPlayer)
            && survivorNpc.m_5448_() == null;
    }

    static void show(ServerPlayer serverPlayer, SurvivorNpc survivorNpc, String string, String string1, String string2, SurvivorDialogue.Choice... choices) {
        if (eligible(serverPlayer, survivorNpc)) {
            String string3 = UUID.randomUUID().toString();
            OPEN.put(
                serverPlayer,
                new SurvivorDialogue.Session(
                    survivorNpc.m_20148_(),
                    string3,
                    string,
                    serverPlayer.m_284548_().m_46467_() + 1200L,
                    Arrays.stream(choices).map(SurvivorDialogue.Choice::id).toList()
                )
            );
            JsonObject jsonObject = new JsonObject();
            jsonObject.addProperty("ticket", string3);
            jsonObject.addProperty("parent", PARENT.getOrDefault(serverPlayer, ""));
            jsonObject.addProperty("name", survivorNpc.m_7755_().getString());
            jsonObject.addProperty("faction", survivorNpc.faction().label());
            jsonObject.addProperty("entity", survivorNpc.m_19879_());
            jsonObject.addProperty("line", string1);
            jsonObject.addProperty("detail", string2);
            JsonArray jsonArray = new JsonArray();

            for (SurvivorDialogue.Choice choice : choices) {
                JsonObject jsonObject1 = new JsonObject();
                jsonObject1.addProperty("id", choice.id());
                jsonObject1.addProperty("label", choice.label());
                jsonArray.add(jsonObject1);
            }

            jsonObject.add("choices", jsonArray);
            Net.toPlayer(serverPlayer, "npcDialogue", jsonObject.toString());
        }
    }

    public static void receive(ServerPlayer serverPlayer, JsonObject jsonObject) {
        String string = string(jsonObject, "ticket");
        String string1 = string(jsonObject, "action");
        SurvivorDialogue.Session session = OPEN.get(serverPlayer);
        if (session != null && matches(session.ticket(), string) && string1 != null) {
            if (string1.equals("exit")) {
                OPEN.remove(serverPlayer);
            } else if (offered(session.allowed(), string1)) {
                SurvivorNpc survivorNpc = find(serverPlayer, session);
                if (survivorNpc == null) {
                    close(serverPlayer, session);
                } else {
                    OPEN.remove(serverPlayer);
                    PARENT.put(serverPlayer, session.ticket());

                    try {
                        String string2 = session.kind();
                        switch (string2) {
                            case "errand":
                                SurvivorErrands.chooseDialog(serverPlayer, survivorNpc, string1);
                                break;
                            case "recovery":
                                CampRecovery.choose(serverPlayer, survivorNpc, string1);
                                break;
                            case "outpost":
                                SurvivorOutpost.chooseDialog(serverPlayer, survivorNpc, string1);
                        }
                    } finally {
                        PARENT.remove(serverPlayer);
                        if (!OPEN.containsKey(serverPlayer)) {
                            sendClose(serverPlayer, session.ticket());
                        }
                    }
                }
            }
        }
    }

    static boolean offered(List<String> list, String string) {
        return string != null && string.length() <= 32 && list.contains(string);
    }

    static boolean matches(String string, String string1) {
        return string != null && string1 != null && string1.length() <= 40 && string.equals(string1);
    }

    private static String string(JsonObject jsonObject, String string) {
        return jsonObject.has(string) && jsonObject.get(string).isJsonPrimitive() && jsonObject.getAsJsonPrimitive(string).isString()
            ? jsonObject.get(string).getAsString()
            : null;
    }

    static SurvivorNpc find(ServerPlayer serverPlayer, SurvivorDialogue.Session session) {
        ServerLevel serverLevel = serverPlayer.m_284548_();
        return serverLevel.m_46467_() < session.until()
                && serverLevel.m_8791_(session.npc()) instanceof SurvivorNpc survivorNpc
                && eligible(serverPlayer, survivorNpc)
            ? survivorNpc
            : null;
    }

    private static void sendClose(ServerPlayer serverPlayer, String string) {
        JsonObject jsonObject = new JsonObject();
        jsonObject.addProperty("close", string);
        Net.toPlayer(serverPlayer, "npcDialogue", jsonObject.toString());
    }

    private static void close(ServerPlayer serverPlayer, SurvivorDialogue.Session session) {
        OPEN.remove(serverPlayer);
        sendClose(serverPlayer, session.ticket());
    }

    @SubscribeEvent
    public static void tick(PlayerTickEvent playerTickEvent) {
        if (playerTickEvent.phase == Phase.END && playerTickEvent.player instanceof ServerPlayer serverPlayer) {
            SurvivorDialogue.Session session = OPEN.get(serverPlayer);
            if (session != null && (serverPlayer.f_20916_ > 0 || serverPlayer.f_19797_ % 5 == 0) && find(serverPlayer, session) == null) {
                close(serverPlayer, session);
            }
        }
    }

    @SubscribeEvent
    public static void logout(PlayerLoggedOutEvent playerLoggedOutEvent) {
        if (playerLoggedOutEvent.getEntity() instanceof ServerPlayer serverPlayer) {
            OPEN.remove(serverPlayer);
            PARENT.remove(serverPlayer);
        }
    }

    @SubscribeEvent
    public static void changedDimension(PlayerChangedDimensionEvent playerChangedDimensionEvent) {
        if (playerChangedDimensionEvent.getEntity() instanceof ServerPlayer serverPlayer) {
            SurvivorDialogue.Session session = OPEN.get(serverPlayer);
            if (session != null) {
                close(serverPlayer, session);
            }
        }
    }

    record Choice(String id, String label) {
    }

    record Session(UUID npc, String ticket, String kind, long until, List<String> allowed) {
    }
}
