package dev.shootermode.data;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.shootermode.ShooterMod;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraftforge.fml.loading.FMLPaths;

public final class Settings {
    public static final String G_GAME = "game";
    public static final String G_DOWNED = "downed";
    public static final String G_RULES = "rules";
    public static final String G_BR = "br";
    public static final String G_RADAR = "radar";
    public static final List<SettingDef> DEFS = new ArrayList<>();
    private static final Map<String, Double> VALUES = new LinkedHashMap<>();
    public static List<String> bannedItems = new ArrayList<>(List.of("ashvehicle:nuclearbombitem"));
    public static List<String> placeAllowed = new ArrayList<>(List.of("skyfront:shahed_terminal", "skyfront:launcher"));
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private static void bool(String string, String string1, String string2, boolean bl) {
        add(new SettingDef(string, string1, string2, SettingDef.Type.BOOL, 0.0, 1.0, bl ? 1.0 : 0.0));
    }

    private static void num(String string, String string1, String string2, int i, int j, int k) {
        add(new SettingDef(string, string1, string2, SettingDef.Type.INT, i, j, k));
    }

    private static void flt(String string, String string1, String string2, double d, double e, double f) {
        add(new SettingDef(string, string1, string2, SettingDef.Type.FLOAT, d, e, f));
    }

    private static void add(SettingDef settingDef) {
        DEFS.add(settingDef);
        VALUES.put(settingDef.key(), settingDef.def());
    }

    private Settings() {
    }

    public static SettingDef def(String string) {
        for (SettingDef settingDef : DEFS) {
            if (settingDef.key().equals(string)) {
                return settingDef;
            }
        }

        return null;
    }

    public static double get(String string) {
        Double double_ = VALUES.get(string);
        return double_ == null ? 0.0 : double_;
    }

    public static boolean bool(String string) {
        return get(string) >= 0.5;
    }

    public static int integer(String string) {
        return (int)Math.round(get(string));
    }

    public static void set(String string, double d) {
        SettingDef settingDef = def(string);
        if (settingDef != null) {
            double e = Math.max(settingDef.min(), Math.min(settingDef.max(), d));
            if (settingDef.type() != SettingDef.Type.FLOAT) {
                e = Math.round(e);
            }

            VALUES.put(string, e);
        }
    }

    public static Map<String, Double> values() {
        return VALUES;
    }

    public static String toJson() {
        JsonObject jsonObject = new JsonObject();
        JsonObject jsonObject1 = new JsonObject();
        VALUES.forEach(jsonObject1::addProperty);
        jsonObject.add("values", jsonObject1);
        JsonArray jsonArray = new JsonArray();
        bannedItems.forEach(jsonArray::add);
        jsonObject.add("bannedItems", jsonArray);
        JsonArray jsonArray1 = new JsonArray();
        placeAllowed.forEach(jsonArray1::add);
        jsonObject.add("placeAllowed", jsonArray1);
        return GSON.toJson((JsonElement)jsonObject);
    }

    public static void fromJson(String string) {
        try {
            JsonObject jsonObject = JsonParser.parseString(string).getAsJsonObject();
            if (jsonObject.has("values")) {
                JsonObject jsonObject1 = jsonObject.getAsJsonObject("values");

                for (String string1 : jsonObject1.keySet()) {
                    try {
                        set(string1, jsonObject1.get(string1).getAsDouble());
                    } catch (RuntimeException runtimeException) {
                    }
                }
            }

            if (jsonObject.has("bannedItems")) {
                ArrayList arrayList = new ArrayList();
                jsonObject.getAsJsonArray("bannedItems").forEach(jsonElement -> arrayList.add(jsonElement.getAsString()));
                bannedItems = arrayList;
            }

            if (jsonObject.has("placeAllowed")) {
                ArrayList arrayList1 = new ArrayList();
                jsonObject.getAsJsonArray("placeAllowed").forEach(jsonElement -> arrayList1.add(jsonElement.getAsString()));
                placeAllowed = arrayList1;
            }
        } catch (RuntimeException runtimeException1) {
            ShooterMod.LOGGER.error("Не удалось разобрать настройки", (Throwable)runtimeException1);
        }
    }

    private static Path file() {
        return FMLPaths.CONFIGDIR.get().resolve("shootermode").resolve("settings.json");
    }

    public static void load() {
        Path path = file();
        if (!Files.exists(path)) {
            save();
        } else {
            try {
                fromJson(Files.readString(path));
            } catch (IOException iOException) {
                ShooterMod.LOGGER.error("Не удалось прочитать settings.json", (Throwable)iOException);
            }
        }
    }

    public static void save() {
        Path path = file();

        try {
            Files.createDirectories(path.getParent());
            Files.writeString(path, toJson());
        } catch (IOException iOException) {
            ShooterMod.LOGGER.error("Не удалось сохранить settings.json", (Throwable)iOException);
        }
    }

    static {
        num("npcAutoSprayPause", "game", "Выживание: пауза NPC между автоматическими очередями, тики", 12, 20, 16);
        num("joinTime", "game", "Время выбора команды и класса, с", 5, 300, 30);
        num("countdown", "game", "Отсчёт перед стартом, с", 0, 60, 10);
        num("roundTime", "game", "Длительность раунда, мин", 1, 180, 15);
        num("respawnDelay", "game", "Время до возрождения после смерти, с", 1, 120, 10);
        num("respawnLimit", "game", "Возрождений на игрока, потом наблюдатель (0 = без лимита)", 0, 99, 3);
        num("tdmTickets", "game", "Стенка: общий пул возрождений команды (0 = без общего лимита)", 0, 999, 0);
        num("capTarget", "game", "Точки: очков для победы", 10, 5000, 300);
        num("capTime", "game", "Точки: время захвата одним игроком, с", 5, 180, 20);
        num("maxTeamDiff", "game", "Допустимая разница в численности команд", 1, 10, 1);
        bool("friendlyFire", "game", "Огонь по своим", false);
        bool("allowClassChange", "game", "Смена класса при возрождении", true);
        bool("restoreInventory", "game", "Возвращать вещи и позицию после матча", true);
        bool("spectateAfter", "game", "После матча все становятся наблюдателями, пока админ не запустит следующий", true);
        bool("restoreMap", "game", "Восстанавливать карту (блоки и техника) после матча", true);
        bool("testMode", "game", "Тестовый режим (матч не кончается без врагов)", false);
        bool("downedEnabled", "downed", "Потеря сознания вместо смерти (командные режимы)", true);
        num("downedTime", "downed", "Время до смерти, с", 3, 120, 10);
        flt("reviveTime", "downed", "Время подъёма медиком, с", 0.2, 10.0, 1.0);
        flt("reviveHealth", "downed", "Здоровье после подъёма (ед., 2 = сердце)", 1.0, 20.0, 6.0);
        bool("reviveAnyClass", "downed", "Поднимать могут все классы (иначе только медик)", false);
        bool("downedFinishOff", "downed", "Лежачего можно добить", false);
        bool("noPlace", "rules", "Запретить установку блоков (строительство)", true);
        bool("breakBlocks", "rules", "Разрешить ломание блоков", true);
        num("breakSpeed", "rules", "Скорость ломания блоков, % от обычной", 1, 100, 20);
        bool("explosionBreak", "rules", "Взрывы разрушают блоки", true);
        bool("explosionNoDrops", "rules", "Разрушенные взрывом блоки не выпадают", true);
        num("spawnProtect", "rules", "Радиус защиты зоны спавна, блоков (0 = выкл.)", 0, 64, 12);
        num("respawnInvuln", "rules", "Неуязвимость после возрождения, с", 0, 15, 3);
        bool("noMobDamage", "rules", "Мобы не атакуют игроков в матче", false);
        num("brRadius", "br", "Радиус случайного спавна вокруг центра, блоков", 20, 5000, 300);
        bool("brBorder", "br", "Сужающаяся зона", false);
        num("brBorderEnd", "br", "Конечный радиус зоны, блоков", 5, 1000, 25);
        num("brBorderDelay", "br", "Задержка до начала сужения, с", 0, 900, 120);
        num("brBorderTime", "br", "Длительность сужения, с", 20, 3600, 300);
        bool("brDowned", "br", "Потеря сознания в битве", false);
        bool("radarEnabled", "radar", "Радар союзников включён", true);
        num("radarRange", "radar", "Дальность радара, блоков", 20, 500, 100);
        bool("radarNames", "radar", "Подписывать союзников на радаре", true);
        bool("radarDowned", "radar", "Показывать лежащих союзников", true);
        bool("radarTerrain", "radar", "Рельеф на радаре (карта)", true);
        bool("showMarkers", "radar", "Метки в мире: луч, область и подпись точек (админам вне матча; точки захвата — всем в матче)", true);
        bool("radarMarkPoints", "radar", "Показывать точки захвата на радаре", true);
    }
}
