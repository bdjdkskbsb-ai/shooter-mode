package dev.shootermode.data;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import dev.shootermode.ShooterMod;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;

public class MapData {
    public List<MapData.Pos> spawns0 = new ArrayList<>();
    public List<MapData.Pos> spawns1 = new ArrayList<>();
    public List<MapData.CapPoint> points = new ArrayList<>();
    public MapData.Pos brCenter = null;
    public MapData.Pos lobby = null;
    public String team0Name = "Красные";
    public String team1Name = "Синие";
    public int team0Color = 16733525;
    public int team1Color = 5614335;
    public String borderDim = null;
    public double[] borderBackup = null;
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static MapData current = new MapData();
    private static Path path;

    public List<MapData.Pos> spawns(int i) {
        return i == 0 ? this.spawns0 : this.spawns1;
    }

    public static MapData get() {
        return current;
    }

    public static void replace(MapData mapData) {
        if (mapData == null) {
            throw new IllegalArgumentException("Данные карты отсутствуют");
        } else {
            mapData.normalize();
            current = mapData;
        }
    }

    public static String toJson() {
        return GSON.toJson(current);
    }

    public static MapData parse(String string) {
        MapData mapData = GSON.fromJson(string, MapData.class);
        if (mapData == null) {
            throw new IllegalArgumentException("Пустые данные карты");
        } else {
            mapData.normalize();
            return mapData;
        }
    }

    private void normalize() {
        if (this.spawns0 == null) {
            this.spawns0 = new ArrayList<>();
        }

        if (this.spawns1 == null) {
            this.spawns1 = new ArrayList<>();
        }

        if (this.points == null) {
            this.points = new ArrayList<>();
        }

        this.spawns0.removeIf(pos -> pos == null || pos.dim == null || pos.dim.isBlank());
        this.spawns1.removeIf(pos -> pos == null || pos.dim == null || pos.dim.isBlank());
        this.points.removeIf(capPoint1 -> capPoint1 == null || capPoint1.pos == null || capPoint1.pos.dim == null || capPoint1.pos.dim.isBlank());
        if (this.brCenter != null && (this.brCenter.dim == null || this.brCenter.dim.isBlank())) {
            this.brCenter = null;
        }

        if (this.lobby != null && (this.lobby.dim == null || this.lobby.dim.isBlank())) {
            this.lobby = null;
        }

        if (this.team0Name == null || this.team0Name.isBlank()) {
            this.team0Name = "Красные";
        }

        if (this.team1Name == null || this.team1Name.isBlank()) {
            this.team1Name = "Синие";
        }

        this.team0Color &= 16777215;
        this.team1Color &= 16777215;

        for (MapData.CapPoint capPoint : this.points) {
            if (capPoint.name == null || capPoint.name.isBlank()) {
                capPoint.name = "A";
            }

            capPoint.radius = Math.max(2.0, Math.min(64.0, capPoint.radius));
            capPoint.color &= 16777215;
        }
    }

    public static void load(MinecraftServer minecraftServer) {
        path = minecraftServer.m_129843_(LevelResource.f_78182_).resolve("shootermode_map.json");
        current = new MapData();
        if (Files.exists(path)) {
            try {
                current = parse(Files.readString(path));
            } catch (RuntimeException | IOException iOException) {
                ShooterMod.LOGGER.error("Не удалось прочитать данные карты", (Throwable)iOException);
            }
        }
    }

    public static void save() {
        if (path != null) {
            try {
                Files.writeString(path, toJson());
            } catch (IOException iOException) {
                ShooterMod.LOGGER.error("Не удалось сохранить данные карты", (Throwable)iOException);
            }
        }
    }

    public static class CapPoint {
        public String name = "A";
        public MapData.Pos pos = new MapData.Pos();
        public double radius = 8.0;
        public int color = 16768290;
    }

    public static class Pos {
        public String dim = "minecraft:overworld";
        public double x;
        public double y;
        public double z;
        public float yaw;

        public Pos() {
        }

        public Pos(String string, double d, double e, double f, float g) {
            this.dim = string;
            this.x = d;
            this.y = e;
            this.z = f;
            this.yaw = g;
        }
    }
}
