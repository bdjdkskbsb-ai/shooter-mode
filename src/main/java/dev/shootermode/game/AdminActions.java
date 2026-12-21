package dev.shootermode.game;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.shootermode.data.ClassDef;
import dev.shootermode.data.ClassStore;
import dev.shootermode.data.ConfigStore;
import dev.shootermode.data.KitUtil;
import dev.shootermode.data.MapData;
import dev.shootermode.data.Settings;
import dev.shootermode.net.Net;
import dev.shootermode.survival.SurvivalEvents;
import dev.shootermode.survival.SurvivalLaunch;
import dev.shootermode.survival.SurvivalScope;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.levelgen.Heightmap.Types;

public final class AdminActions {
    private static final int MAX_CONFIG_CHUNKS = 256;
    private static final int MAX_CONFIG_CHARS = 1048576;
    private static final Map<UUID, AdminActions.ConfigUpload> CONFIG_UPLOADS = new HashMap<>();

    private AdminActions() {
    }

    public static void handle(ServerPlayer serverPlayer, JsonObject jsonObject) {
        if (!serverPlayer.m_20310_(2)) {
            serverPlayer.m_213846_(Component.m_237113_("Нужны права оператора.").m_130940_(ChatFormatting.RED));
        } else {
            String string = str(jsonObject, "a");
            MapData mapData = MapData.get();
            switch (string) {
                case "open":
                    sendSnapshot(serverPlayer, true);
                    return;
                case "start":
                    GameManager.Mode mode = GameManager.Mode.byId(str(jsonObject, "mode"));
                    if (mode == null) {
                        return;
                    }

                    String string7 = GameManager.start(mode);
                    if (string7 != null) {
                        serverPlayer.m_213846_(Component.m_237113_(string7).m_130940_(ChatFormatting.RED));
                    }
                    break;
                case "stop":
                    if (!GameManager.stop()) {
                        serverPlayer.m_213846_(Component.m_237113_("Матч не идёт.").m_130940_(ChatFormatting.YELLOW));
                    }
                    break;
                case "survivalPreview":
                    SurvivalLaunch.preview(serverPlayer, jsonObject);
                    return;
                case "survivalStart":
                    SurvivalLaunch.start(serverPlayer, jsonObject);
                    sendSnapshot(serverPlayer, false);
                    return;
                case "survivalResume":
                    SurvivalLaunch.resume(serverPlayer);
                    return;
                case "survivalStop":
                    SurvivalEvents.stop(serverPlayer.m_284548_().m_7654_());
                    serverPlayer.m_213846_(Component.m_237113_("Выживание остановлено. Прогресс мира сохранён."));
                    break;
                case "release":
                    int t = GameManager.releaseHeld();
                    serverPlayer.m_213846_(Component.m_237113_("Возвращено в игру: " + t).m_130940_(ChatFormatting.GREEN));
                    break;
                case "set":
                    Settings.set(str(jsonObject, "k"), jsonObject.get("v").getAsDouble());
                    Settings.save();
                    broadcastSettings();
                    break;
                case "banAdd":
                    String string4 = str(jsonObject, "id").trim();
                    if (!string4.isEmpty() && !Settings.bannedItems.contains(string4)) {
                        Settings.bannedItems.add(string4);
                    }

                    Settings.save();
                    break;
                case "banRemove":
                    Settings.bannedItems.remove(str(jsonObject, "id"));
                    Settings.save();
                    break;
                case "placeAdd":
                    String string3 = str(jsonObject, "id").trim();
                    if (!string3.isEmpty() && !Settings.placeAllowed.contains(string3)) {
                        Settings.placeAllowed.add(string3);
                    }

                    Settings.save();
                    broadcastSettings();
                    break;
                case "placeRemove":
                    Settings.placeAllowed.remove(str(jsonObject, "id"));
                    Settings.save();
                    broadcastSettings();
                    break;
                case "classNew":
                    String string2 = str(jsonObject, "name").trim();
                    if (string2.isEmpty()) {
                        string2 = "Класс " + (ClassStore.all().size() + 1);
                    }

                    String string6 = uniqueId(string2);
                    ClassDef classDef3 = new ClassDef(string6, string2);
                    classDef3.kit = KitUtil.capture(serverPlayer);
                    ClassStore.all().put(string6, classDef3);
                    ClassStore.save();
                    FieldNoticeServer.success(
                        serverPlayer, Component.m_237113_("Создан класс «" + string2 + "» из вашего инвентаря.").m_130940_(ChatFormatting.GREEN)
                    );
                    break;
                case "classCapture":
                    ClassDef classDef2 = ClassStore.get(str(jsonObject, "id"));
                    if (classDef2 != null) {
                        classDef2.kit = KitUtil.capture(serverPlayer);
                        ClassStore.save();
                        FieldNoticeServer.success(
                            serverPlayer,
                            Component.m_237113_("Набор класса «" + classDef2.name + "» обновлён из вашего инвентаря.").m_130940_(ChatFormatting.GREEN)
                        );
                    }
                    break;
                case "classGive":
                    ClassDef classDef1 = ClassStore.get(str(jsonObject, "id"));
                    if (classDef1 != null) {
                        KitUtil.give(serverPlayer, classDef1);
                        FieldNoticeServer.success(serverPlayer, Component.m_237113_("Выдан набор «" + classDef1.name + "».").m_130940_(ChatFormatting.GREEN));
                    }
                    break;
                case "classEdit":
                    ClassDef classDef = ClassStore.get(str(jsonObject, "id"));
                    if (classDef != null) {
                        if (jsonObject.has("name") && !str(jsonObject, "name").isBlank()) {
                            classDef.name = str(jsonObject, "name");
                        }

                        if (jsonObject.has("desc")) {
                            classDef.description = str(jsonObject, "desc");
                        }

                        if (jsonObject.has("lim")) {
                            classDef.limit = Math.max(0, Math.min(20, jsonObject.get("lim").getAsInt()));
                        }

                        if (jsonObject.has("rev")) {
                            classDef.canRevive = jsonObject.get("rev").getAsBoolean();
                        }

                        ClassStore.save();
                    }
                    break;
                case "classDelete":
                    ClassStore.all().remove(str(jsonObject, "id"));
                    ClassStore.save();
                    break;
                case "configSave":
                    configSave(serverPlayer, str(jsonObject, "name"), false);
                    break;
                case "configExport":
                    configSave(serverPlayer, str(jsonObject, "name"), true);
                    break;
                case "configDelete":
                    configDelete(serverPlayer, str(jsonObject, "name"), str(jsonObject, "source"));
                    break;
                case "configUploadBegin":
                    configUploadBegin(serverPlayer, jsonObject);
                    return;
                case "configUploadChunk":
                    configUploadChunk(serverPlayer, str(jsonObject, "data"));
                    return;
                case "configUploadFinish":
                    configUploadFinish(serverPlayer);
                    break;
                case "configImport":
                    if (GameManager.active()) {
                        serverPlayer.m_213846_(Component.m_237113_("Импорт доступен только между матчами.").m_130940_(ChatFormatting.YELLOW));
                    } else {
                        configImport(serverPlayer, str(jsonObject, "name"), str(jsonObject, "source"));
                    }
                    break;
                case "spawnAdd":
                    int s = jsonObject.get("team").getAsInt();
                    mapData.spawns(s).add(here(serverPlayer));
                    MapData.save();
                    serverPlayer.m_213846_(Component.m_237113_("Точка спавна добавлена (" + mapData.spawns(s).size() + ").").m_130940_(ChatFormatting.GREEN));
                    break;
                case "spawnAddAt":
                    int r = jsonObject.get("team").getAsInt();
                    MapData.Pos pos3 = at(serverPlayer, jsonObject);
                    if ((r == 0 || r == 1) && pos3 != null) {
                        mapData.spawns(r).add(pos3);
                        MapData.save();
                    }
                    break;
                case "spawnMoveAt":
                    int q = jsonObject.get("team").getAsInt();
                    int v = jsonObject.get("i").getAsInt();
                    MapData.Pos pos4 = at(serverPlayer, jsonObject);
                    if ((q == 0 || q == 1) && v >= 0 && v < mapData.spawns(q).size() && pos4 != null) {
                        mapData.spawns(q).set(v, pos4);
                        MapData.save();
                    }
                    break;
                case "spawnDelete":
                    int p = jsonObject.get("team").getAsInt();
                    int u = jsonObject.get("i").getAsInt();
                    if ((p == 0 || p == 1) && u >= 0 && u < mapData.spawns(p).size()) {
                        mapData.spawns(p).remove(u);
                    }

                    MapData.save();
                    break;
                case "spawnClear":
                    mapData.spawns(jsonObject.get("team").getAsInt()).clear();
                    MapData.save();
                    break;
                case "pointAdd":
                    MapData.CapPoint capPoint = new MapData.CapPoint();
                    String string5 = str(jsonObject, "name").trim();
                    capPoint.name = string5.isEmpty() ? String.valueOf((char)(65 + Math.min(25, mapData.points.size()))) : string5;
                    capPoint.pos = here(serverPlayer);
                    capPoint.radius = jsonObject.has("r") ? Math.max(2.0, Math.min(64.0, jsonObject.get("r").getAsDouble())) : 8.0;
                    capPoint.color = color(jsonObject, "color", capPoint.color);
                    mapData.points.add(capPoint);
                    MapData.save();
                    serverPlayer.m_213846_(Component.m_237113_("Точка «" + capPoint.name + "» добавлена.").m_130940_(ChatFormatting.GREEN));
                    break;
                case "pointAddAt":
                    MapData.Pos pos1 = at(serverPlayer, jsonObject);
                    if (pos1 != null) {
                        MapData.CapPoint capPoint1 = new MapData.CapPoint();
                        String string8 = str(jsonObject, "name").trim();
                        capPoint1.name = string8.isEmpty() ? String.valueOf((char)(65 + Math.min(25, mapData.points.size()))) : string8;
                        capPoint1.pos = pos1;
                        capPoint1.radius = jsonObject.has("r") ? Math.max(2.0, Math.min(64.0, jsonObject.get("r").getAsDouble())) : 8.0;
                        capPoint1.color = color(jsonObject, "color", capPoint1.color);
                        mapData.points.add(capPoint1);
                        MapData.save();
                    }
                    break;
                case "pointDelete":
                    int o = jsonObject.get("i").getAsInt();
                    if (o >= 0 && o < mapData.points.size()) {
                        mapData.points.remove(o);
                    }

                    MapData.save();
                    break;
                case "pointRadius":
                    int n = jsonObject.get("i").getAsInt();
                    if (n >= 0 && n < mapData.points.size()) {
                        mapData.points.get(n).radius = Math.max(2.0, Math.min(64.0, jsonObject.get("r").getAsDouble()));
                    }

                    MapData.save();
                    break;
                case "pointMove":
                    int m = jsonObject.get("i").getAsInt();
                    if (m >= 0 && m < mapData.points.size()) {
                        mapData.points.get(m).pos = here(serverPlayer);
                    }

                    MapData.save();
                    break;
                case "pointMoveAt":
                    int l = jsonObject.get("i").getAsInt();
                    MapData.Pos pos2 = at(serverPlayer, jsonObject);
                    if (l >= 0 && l < mapData.points.size() && pos2 != null) {
                        mapData.points.get(l).pos = pos2;
                        MapData.save();
                    }
                    break;
                case "pointColor":
                    int k = jsonObject.get("i").getAsInt();
                    if (k >= 0 && k < mapData.points.size()) {
                        mapData.points.get(k).color = color(jsonObject, "color", mapData.points.get(k).color);
                        MapData.save();
                    }
                    break;
                case "brSet":
                    mapData.brCenter = here(serverPlayer);
                    MapData.save();
                    break;
                case "brClear":
                    mapData.brCenter = null;
                    MapData.save();
                    break;
                case "lobbySet":
                    mapData.lobby = here(serverPlayer);
                    MapData.save();
                    break;
                case "lobbyClear":
                    mapData.lobby = null;
                    MapData.save();
                    break;
                case "names":
                    if (!str(jsonObject, "n0").isBlank()) {
                        mapData.team0Name = str(jsonObject, "n0");
                    }

                    if (!str(jsonObject, "n1").isBlank()) {
                        mapData.team1Name = str(jsonObject, "n1");
                    }

                    MapData.save();
                    break;
                case "teamColor":
                    int j = jsonObject.get("team").getAsInt();
                    if (j == 0) {
                        mapData.team0Color = color(jsonObject, "color", mapData.team0Color);
                    } else if (j == 1) {
                        mapData.team1Color = color(jsonObject, "color", mapData.team1Color);
                    }

                    MapData.save();
                    break;
                case "tp":
                    MapData.Pos pos = null;
                    String string1 = str(jsonObject, "kind");
                    int i = jsonObject.has("i") ? jsonObject.get("i").getAsInt() : 0;
                    switch (string1) {
                        case "s0":
                            pos = i < mapData.spawns0.size() ? mapData.spawns0.get(i) : null;
                            break;
                        case "s1":
                            pos = i < mapData.spawns1.size() ? mapData.spawns1.get(i) : null;
                            break;
                        case "point":
                            pos = i < mapData.points.size() ? mapData.points.get(i).pos : null;
                            break;
                        case "br":
                            pos = mapData.brCenter;
                            break;
                        case "lobby":
                            pos = mapData.lobby;
                    }

                    if (pos != null) {
                        GameManager.teleport(serverPlayer, pos);
                    }
            }

            MapMarkers.sendInfoAll();
            sendSnapshot(serverPlayer, false);
        }
    }

    private static String str(JsonObject jsonObject, String string) {
        return jsonObject.has(string) && !jsonObject.get(string).isJsonNull() ? jsonObject.get(string).getAsString() : "";
    }

    private static String hex(int i) {
        return String.format(Locale.ROOT, "%06X", i & 16777215);
    }

    private static JsonObject mapPos(MapData.Pos pos) {
        JsonObject jsonObject = new JsonObject();
        jsonObject.addProperty("x", pos.x);
        jsonObject.addProperty("y", pos.y);
        jsonObject.addProperty("z", pos.z);
        jsonObject.addProperty("dim", pos.dim);
        return jsonObject;
    }

    private static MapData.Pos here(ServerPlayer serverPlayer) {
        return new MapData.Pos(
            serverPlayer.m_9236_().m_46472_().m_135782_().toString(),
            Math.round(serverPlayer.m_20185_() * 100.0) / 100.0,
            Math.round(serverPlayer.m_20186_() * 100.0) / 100.0,
            Math.round(serverPlayer.m_20189_() * 100.0) / 100.0,
            serverPlayer.m_146908_()
        );
    }

    private static MapData.Pos at(ServerPlayer serverPlayer, JsonObject jsonObject) {
        if (jsonObject.has("x") && jsonObject.has("z")) {
            double d = jsonObject.get("x").getAsDouble();
            double e = jsonObject.get("z").getAsDouble();
            if (Double.isFinite(d) && Double.isFinite(e) && !(Math.abs(d) > 3.0E7) && !(Math.abs(e) > 3.0E7)) {
                int i = (int)Math.floor(d);
                int j = (int)Math.floor(e);
                int k = serverPlayer.m_284548_().m_6924_(Types.WORLD_SURFACE, i, j);
                return new MapData.Pos(serverPlayer.m_9236_().m_46472_().m_135782_().toString(), i + 0.5, k, j + 0.5, serverPlayer.m_146908_());
            } else {
                return null;
            }
        } else {
            return null;
        }
    }

    private static int color(JsonObject jsonObject, String string, int i) {
        if (!jsonObject.has(string)) {
            return i;
        } else {
            try {
                String string1 = str(jsonObject, string).trim();
                if (string1.startsWith("#")) {
                    string1 = string1.substring(1);
                }

                long l = Long.parseLong(string1, 16);
                return l >= 0L && l <= 16777215L ? (int)l : i;
            } catch (RuntimeException runtimeException) {
                return i;
            }
        }
    }

    private static void configSave(ServerPlayer serverPlayer, String string, boolean bl) {
        try {
            Path path = bl ? ConfigStore.export(string) : ConfigStore.savePreset(string);
            serverPlayer.m_213846_(
                Component.m_237113_((bl ? "Конфигурация экспортирована: " : "Конфигурация сохранена: ") + path).m_130940_(ChatFormatting.GREEN)
            );
        } catch (Exception exception) {
            serverPlayer.m_213846_(Component.m_237113_("Не удалось сохранить конфигурацию: " + exception.getMessage()).m_130940_(ChatFormatting.RED));
        }
    }

    private static void configDelete(ServerPlayer serverPlayer, String string, String string1) {
        try {
            ConfigStore.delete(string, string1);
            serverPlayer.m_213846_(Component.m_237113_("Конфигурация удалена: " + string).m_130940_(ChatFormatting.GREEN));
        } catch (Exception exception) {
            serverPlayer.m_213846_(Component.m_237113_("Не удалось удалить конфигурацию: " + exception.getMessage()).m_130940_(ChatFormatting.RED));
        }
    }

    private static void configUploadBegin(ServerPlayer serverPlayer, JsonObject jsonObject) {
        CONFIG_UPLOADS.remove(serverPlayer.m_20148_());
        if (GameManager.active()) {
            serverPlayer.m_213846_(Component.m_237113_("Импорт доступен только между матчами.").m_130940_(ChatFormatting.YELLOW));
        } else {
            int i = jsonObject.has("chunks") ? jsonObject.get("chunks").getAsInt() : 0;
            if (i >= 1 && i <= 256) {
                CONFIG_UPLOADS.put(serverPlayer.m_20148_(), new AdminActions.ConfigUpload(i));
            } else {
                serverPlayer.m_213846_(Component.m_237113_("Некорректный размер файла конфигурации.").m_130940_(ChatFormatting.RED));
            }
        }
    }

    private static void configUploadChunk(ServerPlayer serverPlayer, String string) {
        AdminActions.ConfigUpload configUpload = CONFIG_UPLOADS.get(serverPlayer.m_20148_());
        if (configUpload != null && configUpload.received < configUpload.expected && configUpload.json.length() + string.length() <= 1048576) {
            configUpload.json.append(string);
            configUpload.received++;
        } else {
            CONFIG_UPLOADS.remove(serverPlayer.m_20148_());
            serverPlayer.m_213846_(Component.m_237113_("Передача конфигурации прервана. Попробуйте ещё раз.").m_130940_(ChatFormatting.RED));
        }
    }

    private static void configUploadFinish(ServerPlayer serverPlayer) {
        AdminActions.ConfigUpload configUpload = CONFIG_UPLOADS.remove(serverPlayer.m_20148_());
        if (configUpload != null && configUpload.received == configUpload.expected && !GameManager.active()) {
            try {
                ConfigStore.importJson(configUpload.json.toString());
                broadcastSettings();
                serverPlayer.m_213846_(Component.m_237113_("Конфигурация из выбранного файла импортирована.").m_130940_(ChatFormatting.GREEN));
            } catch (Exception exception) {
                serverPlayer.m_213846_(Component.m_237113_("Не удалось импортировать конфигурацию: " + exception.getMessage()).m_130940_(ChatFormatting.RED));
            }
        } else {
            serverPlayer.m_213846_(Component.m_237113_("Файл конфигурации передан не полностью или матч уже начался.").m_130940_(ChatFormatting.RED));
        }
    }

    private static void configImport(ServerPlayer serverPlayer, String string, String string1) {
        try {
            ConfigStore.importConfig(string, string1);
            broadcastSettings();
            serverPlayer.m_213846_(Component.m_237113_("Конфигурация импортирована: настройки, классы и карта.").m_130940_(ChatFormatting.GREEN));
        } catch (Exception exception) {
            serverPlayer.m_213846_(Component.m_237113_("Не удалось импортировать конфигурацию: " + exception.getMessage()).m_130940_(ChatFormatting.RED));
        }
    }

    private static String uniqueId(String string) {
        String string1 = string.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "_").replaceAll("^_+|_+$", "");
        if (string1.isEmpty()) {
            string1 = "class";
        }

        String string2 = string1;
        int i = 2;

        while (ClassStore.all().containsKey(string2)) {
            string2 = string1 + "_" + i++;
        }

        return string2;
    }

    public static void broadcastSettings() {
        if (GameManager.server != null) {
            String string = Settings.toJson();

            for (ServerPlayer serverPlayer : GameManager.server.m_6846_().m_11314_()) {
                Net.toPlayer(serverPlayer, "settings", string);
            }
        }
    }

    public static void sendSnapshot(ServerPlayer serverPlayer, boolean bl) {
        JsonObject jsonObject = new JsonObject();
        jsonObject.addProperty("open", bl);
        jsonObject.add("settings", JsonParser.parseString(Settings.toJson()));
        JsonArray jsonArray = new JsonArray();

        for (ClassDef classDef : ClassStore.all().values()) {
            JsonObject jsonObject1 = new JsonObject();
            jsonObject1.addProperty("id", classDef.id);
            jsonObject1.addProperty("n", classDef.name);
            jsonObject1.addProperty("d", classDef.description);
            jsonObject1.addProperty("lim", classDef.limit);
            jsonObject1.addProperty("rev", classDef.canRevive);
            JsonArray jsonArray1 = new JsonArray();
            var list = KitUtil.summary(classDef);
            list.forEach(jsonArray1::add);
            jsonObject1.add("items", jsonArray1);
            jsonArray.add(jsonObject1);
        }

        jsonObject.add("classes", jsonArray);
        MapData mapData = MapData.get();
        JsonObject jsonObject4 = new JsonObject();
        jsonObject4.addProperty("s0", mapData.spawns0.size());
        jsonObject4.addProperty("s1", mapData.spawns1.size());
        jsonObject4.addProperty("n0", mapData.team0Name);
        jsonObject4.addProperty("n1", mapData.team1Name);
        jsonObject4.addProperty("c0", hex(mapData.team0Color));
        jsonObject4.addProperty("c1", hex(mapData.team1Color));
        jsonObject4.addProperty("dim", serverPlayer.m_9236_().m_46472_().m_135782_().toString());
        JsonArray jsonArray3 = new JsonArray();

        for (int i = 0; i < 2; i++) {
            int j = 0;

            for (MapData.Pos pos : mapData.spawns(i)) {
                JsonObject jsonObject2 = mapPos(pos);
                jsonObject2.addProperty("t", i);
                jsonObject2.addProperty("i", j++);
                jsonArray3.add(jsonObject2);
            }
        }

        jsonObject4.add("spawns", jsonArray3);
        JsonArray jsonArray4 = new JsonArray();

        for (MapData.CapPoint capPoint : mapData.points) {
            JsonObject jsonObject6 = mapPos(capPoint.pos);
            jsonObject6.addProperty("n", capPoint.name);
            jsonObject6.addProperty("r", capPoint.radius);
            jsonObject6.addProperty("c", hex(capPoint.color));
            jsonArray4.add(jsonObject6);
        }

        jsonObject4.add("points", jsonArray4);
        jsonObject4.addProperty(
            "br", mapData.brCenter == null ? "не задан" : (int)mapData.brCenter.x + ", " + (int)mapData.brCenter.y + ", " + (int)mapData.brCenter.z
        );
        jsonObject4.addProperty("lobby", mapData.lobby == null ? "не задано" : (int)mapData.lobby.x + ", " + (int)mapData.lobby.y + ", " + (int)mapData.lobby.z);
        jsonObject.add("map", jsonObject4);
        JsonObject jsonObject5 = new JsonObject();
        jsonObject5.addProperty("st", GameManager.state.name());
        jsonObject5.addProperty("status", GameManager.statusLine());
        jsonObject5.addProperty("survivalHere", SurvivalScope.overworld(serverPlayer.m_9236_().m_46472_()));
        jsonObject5.addProperty("survivalEnabled", SurvivalEvents.enabled(serverPlayer.m_284548_().m_7654_()));
        SurvivalEvents.Options options = SurvivalEvents.options(serverPlayer.m_284548_().m_7654_());
        jsonObject5.addProperty("breach", options.breach());
        jsonObject5.addProperty("waves", options.waves());
        jsonObject5.addProperty("survivalPending", SurvivalLaunch.pending(serverPlayer));
        jsonObject.add("game", jsonObject5);
        JsonArray jsonArray5 = new JsonArray();
        Settings.bannedItems.forEach(jsonArray5::add);
        jsonObject.add("banned", jsonArray5);
        JsonArray jsonArray6 = new JsonArray();
        Settings.placeAllowed.forEach(jsonArray6::add);
        jsonObject.add("placeAllowed", jsonArray6);
        JsonArray jsonArray2 = new JsonArray();

        for (ConfigStore.Entry entry : ConfigStore.list()) {
            JsonObject jsonObject3 = new JsonObject();
            jsonObject3.addProperty("n", entry.name());
            jsonObject3.addProperty("src", entry.source());
            jsonArray2.add(jsonObject3);
        }

        jsonObject.add("configs", jsonArray2);
        Net.toPlayer(serverPlayer, "admin", jsonObject.toString());
    }

    private static final class ConfigUpload {
        final StringBuilder json = new StringBuilder();
        final int expected;
        int received;

        ConfigUpload(int i) {
            this.expected = i;
        }
    }
}
