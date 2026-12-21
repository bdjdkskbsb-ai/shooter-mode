package dev.shootermode.data;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;
import net.minecraftforge.fml.loading.FMLPaths;

public final class ConfigStore {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final String FORMAT = "shootermode-config";

    private ConfigStore() {
    }

    private static Path root() {
        return FMLPaths.CONFIGDIR.get().resolve("shootermode");
    }

    private static Path directory(String string) {
        return root().resolve("export".equals(string) ? "exports" : "configs");
    }

    private static String cleanName(String string) {
        String string1 = string == null ? "" : string.trim();
        if (string1.toLowerCase(Locale.ROOT).endsWith(".json")) {
            string1 = string1.substring(0, string1.length() - 5);
        }

        string1 = string1.trim();
        if (string1.isEmpty()) {
            string1 = "config";
        }

        if (string1.length() <= 64 && !string1.contains("..") && !string1.startsWith(".") && string1.matches("[\\p{L}\\p{N}_. -]+")) {
            return string1;
        } else {
            throw new IllegalArgumentException("Имя файла: только буквы, цифры, пробел, точка, '-' и '_' (до 64 символов).");
        }
    }

    private static Path file(String string, String string1) {
        return directory(string1).resolve(cleanName(string) + ".json");
    }

    public static List<ConfigStore.Entry> list() {
        ArrayList arrayList = new ArrayList();

        for (String string : new String[]{"config", "export"}) {
            Path path = directory(string);
            if (Files.isDirectory(path)) {
                try (var stream = Files.list(path)) {
                    stream.filter(path1 -> Files.isRegularFile(path1))
                        .filter(path1 -> path1.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".json"))
                        .forEach(path1 -> {
                            String string2 = path1.getFileName().toString();
                            arrayList.add(new ConfigStore.Entry(string2.substring(0, string2.length() - 5), string, path1));
                        });
                } catch (IOException iOException) {
                }
            }
        }

        arrayList.sort(Comparator.comparing(ConfigStore.Entry::name, String.CASE_INSENSITIVE_ORDER).thenComparing(ConfigStore.Entry::source));
        return arrayList;
    }

    private static JsonObject bundle() {
        JsonObject jsonObject = new JsonObject();
        jsonObject.addProperty("format", "shootermode-config");
        jsonObject.addProperty("version", 1);
        jsonObject.add("settings", JsonParser.parseString(Settings.toJson()));
        jsonObject.add("classes", JsonParser.parseString(ClassStore.toJson()));
        JsonObject jsonObject1 = JsonParser.parseString(MapData.toJson()).getAsJsonObject();
        jsonObject1.remove("borderDim");
        jsonObject1.remove("borderBackup");
        jsonObject.add("map", jsonObject1);
        return jsonObject;
    }

    public static Path savePreset(String string) throws IOException {
        return write(string, "config");
    }

    public static Path export(String string) throws IOException {
        return write(string, "export");
    }

    public static void delete(String string, String string1) throws IOException {
        Files.delete(file(string, string1));
    }

    private static Path write(String string, String string1) throws IOException {
        Path path = file(string, string1);
        Files.createDirectories(path.getParent());
        Files.writeString(path, GSON.toJson((JsonElement)bundle()));
        return path;
    }

    public static void importConfig(String string, String string1) throws IOException {
        Path path = file(string, string1);
        if (!Files.isRegularFile(path)) {
            throw new IOException("Файл не найден: " + path);
        } else {
            importJson(Files.readString(path));
        }
    }

    public static void importJson(String string) throws IOException {
        JsonObject jsonObject = JsonParser.parseString(string).getAsJsonObject();
        if (jsonObject.has("format") && "shootermode-config".equals(jsonObject.get("format").getAsString())) {
            if (jsonObject.get("version").getAsInt() != 1) {
                throw new IllegalArgumentException("Неподдерживаемая версия конфигурации.");
            } else if (jsonObject.has("settings")
                && jsonObject.get("settings").isJsonObject()
                && jsonObject.has("classes")
                && jsonObject.get("classes").isJsonArray()
                && jsonObject.has("map")
                && jsonObject.get("map").isJsonObject()) {
                var list = ClassStore.parse(jsonObject.get("classes").toString());
                JsonObject jsonObject1 = jsonObject.getAsJsonObject("map");
                jsonObject1.remove("borderDim");
                jsonObject1.remove("borderBackup");
                MapData mapData = MapData.parse(jsonObject1.toString());
                Settings.fromJson(jsonObject.get("settings").toString());
                ClassStore.replaceAll(list);
                MapData.replace(mapData);
                Settings.save();
                ClassStore.save();
                MapData.save();
            } else {
                throw new IllegalArgumentException("В конфигурации должны быть разделы settings, classes и map.");
            }
        } else {
            throw new IllegalArgumentException("Это не файл конфигурации Shooter Mode.");
        }
    }

    public record Entry(String name, String source, Path path) {
    }
}
