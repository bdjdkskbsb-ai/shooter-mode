package dev.shootermode.game;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.shootermode.data.MapData;
import dev.shootermode.net.Net;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;

public final class MapMarkers {
    private MapMarkers() {
    }

    public static void tick(long l) {
        if (GameManager.server != null && l % 10L == 0L) {
            for (ServerPlayer serverPlayer : GameManager.server.m_6846_().m_11314_()) {
                sendInfo(serverPlayer);
            }
        }
    }

    public static void forget(ServerPlayer serverPlayer) {
    }

    public static void sendInfoAll() {
        if (GameManager.server != null) {
            for (ServerPlayer serverPlayer : GameManager.server.m_6846_().m_11314_()) {
                sendInfo(serverPlayer);
            }
        }
    }

    private static boolean full(ServerPlayer serverPlayer) {
        return serverPlayer.m_20310_(2) && (!GameManager.active() || serverPlayer.m_7500_());
    }

    private static JsonObject pos(String string, MapData.Pos pos, int i) {
        JsonObject jsonObject = new JsonObject();
        jsonObject.addProperty("n", string);
        jsonObject.addProperty("x", Math.round(pos.x * 10.0) / 10.0);
        jsonObject.addProperty("y", Math.round(pos.y * 10.0) / 10.0);
        jsonObject.addProperty("z", Math.round(pos.z * 10.0) / 10.0);
        jsonObject.addProperty("dim", pos.dim);
        jsonObject.addProperty("t", i);
        return jsonObject;
    }

    public static void sendInfo(ServerPlayer serverPlayer) {
        MapData mapData = MapData.get();
        PlayerData playerData = GameManager.data(serverPlayer);
        boolean bl = full(serverPlayer);
        JsonObject jsonObject = new JsonObject();
        jsonObject.addProperty("full", bl);
        JsonArray jsonArray = new JsonArray();
        jsonArray.add(mapData.team0Color);
        jsonArray.add(mapData.team1Color);
        jsonObject.add("colors", jsonArray);
        JsonArray jsonArray1 = new JsonArray();
        JsonArray jsonArray2 = new JsonArray();
        if (bl) {
            for (int i = 0; i < mapData.spawns0.size(); i++) {
                jsonArray1.add(pos("Спавн " + mapData.team0Name + " " + (i + 1), mapData.spawns0.get(i), 0));
            }

            for (int j = 0; j < mapData.spawns1.size(); j++) {
                jsonArray1.add(pos("Спавн " + mapData.team1Name + " " + (j + 1), mapData.spawns1.get(j), 1));
            }

            for (MapData.CapPoint capPoint : mapData.points) {
                JsonObject jsonObject1 = pos(capPoint.name, capPoint.pos, -1);
                jsonObject1.addProperty("r", capPoint.radius);
                jsonObject1.addProperty("color", capPoint.color);
                jsonObject1.addProperty("o", GameManager.active() ? -1 : -2);
                jsonObject1.addProperty("c", false);
                jsonArray2.add(jsonObject1);
            }

            if (mapData.brCenter != null) {
                jsonObject.add("br", pos("Центр битвы", mapData.brCenter, -1));
            }

            if (mapData.lobby != null) {
                jsonObject.add("lobby", pos("Лобби", mapData.lobby, -1));
            }

            if (GameManager.active()) {
                int k = 0;

                for (GameManager.Cap cap1 : GameManager.capList()) {
                    if (k < jsonArray2.size()) {
                        jsonArray2.get(k).getAsJsonObject().addProperty("o", cap1.owner);
                        jsonArray2.get(k).getAsJsonObject().addProperty("c", cap1.contested);
                    }

                    k++;
                }
            }
        } else if (playerData != null && GameManager.active()) {
            if (playerData.team >= 0 && GameManager.isTeamMode()) {
                List list = mapData.spawns(playerData.team);

                for (int l = 0; l < list.size(); l++) {
                    jsonArray1.add(pos("Ваш спавн " + (l + 1), (MapData.Pos)list.get(l), playerData.team));
                }
            }

            if (GameManager.mode == GameManager.Mode.CAPTURE) {
                for (GameManager.Cap cap : GameManager.capList()) {
                    JsonObject jsonObject2 = pos(cap.name, cap.pos, -1);
                    jsonObject2.addProperty("r", cap.radius);
                    jsonObject2.addProperty("color", cap.color);
                    jsonObject2.addProperty("o", cap.owner);
                    jsonObject2.addProperty("c", cap.contested);
                    jsonArray2.add(jsonObject2);
                }
            }
        }

        jsonObject.add("sp", jsonArray1);
        jsonObject.add("pt", jsonArray2);
        Net.toPlayer(serverPlayer, "mapinfo", jsonObject.toString());
    }
}
