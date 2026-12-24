package dev.shootermode.game;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.shootermode.data.ClassDef;
import dev.shootermode.data.ClassStore;
import dev.shootermode.data.KitUtil;
import dev.shootermode.data.MapData;
import dev.shootermode.data.Settings;
import dev.shootermode.net.Net;
import dev.shootermode.survival.SurvivalEvents;
import dev.shootermode.survival.MatchMantlePermit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.ServerScoreboard;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.level.levelgen.Heightmap.Types;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Team.Visibility;
import net.minecraftforge.registries.ForgeRegistries;

public final class GameManager {
    public static MinecraftServer server;
    public static GameManager.Mode mode = GameManager.Mode.TDM;
    public static GameManager.State state = GameManager.State.IDLE;
    private static int phaseTicks;
    private static int roundTicks;
    private static long tick;
    private static final int[] score = new int[2];
    private static final int[] tickets = new int[2];
    private static final int[] spawnCursor = new int[2];
    private static final Map<UUID, PlayerData> players = new LinkedHashMap<>();
    private static final List<GameManager.Cap> caps = new ArrayList<>();
    private static final Map<UUID, GameManager.Revive> revives = new HashMap<>();
    private static final Random RNG = new Random();
    private static boolean borderApplied = false;
    private static final String KEY_PREMATCH = "shootermode_prematch";
    private static final String KEY_DOWNED = "shootermode_downed";
    private static final String KEY_HOLD = "shootermode_hold";
    private static boolean holdActive = false;
    private static final String[] TEAM_IDS = new String[]{"sm_t0", "sm_t1", "sm_ffa"};
    private static long shrinkScheduledAt = -1L;

    private GameManager() {
    }

    public static boolean active() {
        return state != GameManager.State.IDLE;
    }

    public static PlayerData data(ServerPlayer serverPlayer) {
        return state == GameManager.State.IDLE ? null : players.get(serverPlayer.m_20148_());
    }

    public static boolean isTeamMode() {
        return mode != GameManager.Mode.BR;
    }

    public static Map<UUID, PlayerData> players() {
        return players;
    }

    static List<GameManager.Cap> capList() {
        return caps;
    }

    public static int score(int i) {
        return score[i];
    }

    public static int capOwner(int i) {
        return i < caps.size() ? caps.get(i).owner : -2;
    }

    public static double capProgress(int i) {
        return i < caps.size() ? caps.get(i).progress : 0.0;
    }

    public static String start(GameManager.Mode modex) {
        if (server == null) {
            return "Сервер не готов";
        } else if (SurvivalEvents.enabled(server)) {
            return "Сначала отключите режим Survival.";
        } else if (state != GameManager.State.IDLE) {
            return "Матч уже идёт. Сначала остановите его.";
        } else if (MapRestore.restoring()) {
            return "Идёт восстановление карты (" + MapRestore.status() + "). Подождите.";
        } else if (ClassStore.all().isEmpty()) {
            return "Нет ни одного класса (вкладка «Классы»).";
        } else {
            MapData mapData = MapData.get();
            if (modex != GameManager.Mode.BR) {
                if (mapData.spawns0.isEmpty() || mapData.spawns1.isEmpty()) {
                    return "Не заданы точки спавна обеих команд (вкладка «Карта»).";
                }

                if (modex == GameManager.Mode.CAPTURE && mapData.points.isEmpty()) {
                    return "Не заданы точки захвата (вкладка «Карта»).";
                }
            } else if (mapData.brCenter == null) {
                return "Не задан центр битвы (вкладка «Карта»).";
            }

            holdActive = false;
            mode = modex;
            players.clear();
            caps.clear();
            revives.clear();
            Arrays.fill(score, 0);
            Arrays.fill(tickets, 0);
            Arrays.fill(spawnCursor, 0);
            tick = 0L;
            setupTeams();
            MapRestore.begin();

            for (ServerPlayer serverPlayer : server.m_6846_().m_11314_()) {
                PlayerData playerData = new PlayerData(serverPlayer.m_20148_(), serverPlayer.m_36316_().getName());
                players.put(serverPlayer.m_20148_(), playerData);
            }

            state = GameManager.State.JOINING;
            phaseTicks = Settings.integer("joinTime") * 20;
            broadcast(Component.m_237113_("Матч «" + modex.label + "» начинается! Выберите команду и класс.").m_130940_(ChatFormatting.GOLD));

            for (PlayerData playerData1 : players.values()) {
                ServerPlayer serverPlayer1 = player(playerData1.id);
                if (serverPlayer1 != null) {
                    sendSelect(serverPlayer1, playerData1, "join");
                }
            }

            return null;
        }
    }

    public static boolean stop() {
        if (state == GameManager.State.IDLE) {
            return false;
        } else {
            broadcast(Component.m_237113_("Матч остановлен администратором.").m_130940_(ChatFormatting.YELLOW));
            cleanup();
            return true;
        }
    }

    private static void beginCountdown() {
        for (PlayerData playerData : new ArrayList<>(players.values())) {
            if (playerData.status == PlayerData.Status.CHOOSING && !playerData.chose) {
                autoAssign(playerData);
            }
        }

        if (mode == GameManager.Mode.CAPTURE) {
            for (MapData.CapPoint capPoint : MapData.get().points) {
                GameManager.Cap cap = new GameManager.Cap();
                cap.name = capPoint.name;
                cap.pos = capPoint.pos;
                cap.radius = capPoint.radius;
                cap.color = capPoint.color;
                caps.add(cap);
            }
        }

        if (mode == GameManager.Mode.TDM) {
            tickets[0] = tickets[1] = Settings.integer("tdmTickets");
        }

        state = GameManager.State.COUNTDOWN;
        MatchMantlePermit.beginRound(server);
        phaseTicks = Settings.integer("countdown") * 20;

        for (PlayerData playerData1 : players.values()) {
            ServerPlayer serverPlayer = player(playerData1.id);
            if (serverPlayer == null) {
                playerData1.status = PlayerData.Status.OFFLINE;
            } else {
                Net.toPlayer(serverPlayer, "select", "{\"close\":true}");
                activatePlayer(serverPlayer, playerData1);
            }
        }

        broadcast(Component.m_237113_("Расходитесь по позициям. Старт через " + Settings.integer("countdown") + " с.").m_130940_(ChatFormatting.GOLD));
        if (phaseTicks <= 0) {
            startRound();
        }
    }

    private static void startRound() {
        MapRestore.flush();
        state = GameManager.State.RUNNING;
        MatchMantlePermit.running();
        roundTicks = Settings.integer("roundTime") * 60 * 20;

        for (PlayerData playerData : players.values()) {
            ServerPlayer serverPlayer = player(playerData.id);
            if (serverPlayer != null) {
                serverPlayer.m_21195_(MobEffects.f_19597_);
                serverPlayer.m_21195_(MobEffects.f_19603_);
                title(serverPlayer, Component.m_237113_("В БОЙ!").m_130944_(ChatFormatting.RED, ChatFormatting.BOLD), Component.m_237113_(mode.label));
            }
        }

        if (mode == GameManager.Mode.BR && Settings.bool("brBorder")) {
            applyBorder();
        }
    }

    private static void activatePlayer(ServerPlayer serverPlayer, PlayerData playerData) {
        stashPrematch(serverPlayer);
        if (playerData.status == PlayerData.Status.SPECTATOR) {
            serverPlayer.m_143403_(GameType.SPECTATOR);
        } else {
            joinTeam(serverPlayer, playerData);
            spawnPlayer(serverPlayer, playerData);
            if (state == GameManager.State.COUNTDOWN) {
                applyFreeze(serverPlayer);
            }
        }
    }

    private static void autoAssign(PlayerData playerData) {
        if (isTeamMode()) {
            int i = teamCount(0, playerData);
            int j = teamCount(1, playerData);
            playerData.team = i < j ? 0 : (j < i ? 1 : RNG.nextInt(2));
        } else {
            playerData.team = -1;
        }

        if (playerData.classId == null || ClassStore.get(playerData.classId) == null || !classAvailable(playerData, playerData.team, playerData.classId)) {
            playerData.classId = null;

            for (ClassDef classDef : ClassStore.all().values()) {
                if (classAvailable(playerData, playerData.team, classDef.id)) {
                    playerData.classId = classDef.id;
                    break;
                }
            }

            if (playerData.classId == null) {
                playerData.classId = ClassStore.first().id;
            }
        }

        playerData.chose = true;
    }

    public static void onChoose(ServerPlayer serverPlayer, JsonObject jsonObject) {
        PlayerData playerData = players.get(serverPlayer.m_20148_());
        if (playerData != null && state != GameManager.State.IDLE) {
            boolean bl = jsonObject.has("spec") && jsonObject.get("spec").getAsBoolean();
            String string = jsonObject.has("class") ? jsonObject.get("class").getAsString() : null;
            int i = jsonObject.has("team") ? jsonObject.get("team").getAsInt() : playerData.team;
            if (playerData.status == PlayerData.Status.DEAD && playerData.respawnTicks > 0) {
                if (Settings.bool("allowClassChange")
                    && string != null
                    && ClassStore.get(string) != null
                    && classAvailable(playerData, playerData.team, string)) {
                    playerData.pendingClass = string;
                    serverPlayer.m_5661_(Component.m_237113_("Класс на следующее возрождение: " + ClassStore.get(string).name), true);
                    sendSelect(serverPlayer, playerData, "respawn");
                }
            } else if (playerData.status == PlayerData.Status.CHOOSING) {
                if (bl) {
                    playerData.status = PlayerData.Status.SPECTATOR;
                    playerData.chose = true;
                    playerData.team = -1;
                    if (state != GameManager.State.JOINING) {
                        activatePlayer(serverPlayer, playerData);
                    }

                    Net.toPlayer(serverPlayer, "select", "{\"close\":true}");
                } else if (string != null && ClassStore.get(string) != null) {
                    if (isTeamMode()) {
                        if (i != 0 && i != 1) {
                            return;
                        }

                        int j = teamCount(i, playerData);
                        int k = teamCount(1 - i, playerData);
                        if (j - k >= Settings.integer("maxTeamDiff") && !Settings.bool("testMode")) {
                            serverPlayer.m_5661_(Component.m_237113_("Эта команда переполнена, выберите другую.").m_130940_(ChatFormatting.RED), true);
                            sendSelectAll();
                            return;
                        }
                    } else {
                        i = -1;
                    }

                    if (!classAvailable(playerData, i, string)) {
                        serverPlayer.m_5661_(Component.m_237113_("Этот класс занят в вашей команде.").m_130940_(ChatFormatting.RED), true);
                        sendSelectAll();
                    } else {
                        playerData.team = i;
                        playerData.classId = string;
                        playerData.chose = true;
                        if (state != GameManager.State.COUNTDOWN && state != GameManager.State.RUNNING) {
                            sendSelectAll();
                        } else {
                            Net.toPlayer(serverPlayer, "select", "{\"close\":true}");
                            activatePlayer(serverPlayer, playerData);
                        }
                    }
                }
            }
        }
    }

    private static int teamCount(int i, PlayerData playerData) {
        int j = 0;

        for (PlayerData playerData1 : players.values()) {
            if (playerData1 != playerData
                && playerData1.team == i
                && playerData1.status != PlayerData.Status.SPECTATOR
                && playerData1.status != PlayerData.Status.OFFLINE
                && playerData1.chose) {
                j++;
            }
        }

        return j;
    }

    private static int classCount(int i, String string, PlayerData playerData) {
        int j = 0;

        for (PlayerData playerData1 : players.values()) {
            if (playerData1 != playerData
                && playerData1.team == i
                && string.equals(playerData1.classId)
                && playerData1.status != PlayerData.Status.SPECTATOR
                && playerData1.status != PlayerData.Status.OFFLINE
                && playerData1.status != PlayerData.Status.OUT
                && playerData1.chose) {
                j++;
            }
        }

        return j;
    }

    private static boolean classAvailable(PlayerData playerData, int i, String string) {
        ClassDef classDef = ClassStore.get(string);
        if (classDef == null) {
            return false;
        } else {
            return classDef.limit > 0 && isTeamMode() ? classCount(i, string, playerData) < classDef.limit : true;
        }
    }

    private static void sendSelectAll() {
        for (PlayerData playerData : players.values()) {
            if (playerData.status == PlayerData.Status.CHOOSING) {
                ServerPlayer serverPlayer = player(playerData.id);
                if (serverPlayer != null) {
                    sendSelect(serverPlayer, playerData, state == GameManager.State.JOINING ? "join" : "late");
                }
            }
        }
    }

    private static void sendSelect(ServerPlayer serverPlayer, PlayerData playerData, String string) {
        prepareChoosingPlayer(serverPlayer);
        JsonObject jsonObject = new JsonObject();
        jsonObject.addProperty("phase", string);
        int i = string.equals("join") ? phaseTicks / 20 : (string.equals("respawn") ? playerData.respawnTicks / 20 : 0);
        jsonObject.addProperty("left", i);
        jsonObject.addProperty("mode", mode.id);
        jsonObject.addProperty("myTeam", playerData.team);
        jsonObject.addProperty("myClass", playerData.classId == null ? "" : playerData.classId);
        jsonObject.addProperty("chosen", playerData.chose);
        JsonArray jsonArray = new JsonArray();
        MapData mapData = MapData.get();

        for (int j = 0; j < 2; j++) {
            JsonObject jsonObject1 = new JsonObject();
            jsonObject1.addProperty("n", j == 0 ? mapData.team0Name : mapData.team1Name);
            jsonObject1.addProperty("c", teamCount(j, null));
            jsonArray.add(jsonObject1);
        }

        jsonObject.add("teams", jsonArray);
        JsonArray jsonArray2 = new JsonArray();

        for (ClassDef classDef : ClassStore.all().values()) {
            JsonObject jsonObject2 = new JsonObject();
            jsonObject2.addProperty("id", classDef.id);
            jsonObject2.addProperty("n", classDef.name);
            jsonObject2.addProperty("d", classDef.description);
            jsonObject2.addProperty("lim", isTeamMode() ? classDef.limit : 0);
            jsonObject2.addProperty("rev", classDef.canRevive);
            jsonObject2.addProperty("t0", classCount(0, classDef.id, null));
            jsonObject2.addProperty("t1", classCount(1, classDef.id, null));
            JsonArray jsonArray1 = new JsonArray();

            for (ClassDef.KitEntry kitEntry : classDef.kit) {
                JsonObject jsonObject3 = new JsonObject();
                jsonObject3.addProperty("s", kitEntry.slot);
                jsonObject3.addProperty("n", kitEntry.nbt);
                jsonArray1.add(jsonObject3);
            }

            jsonObject2.add("kit", jsonArray1);
            jsonArray2.add(jsonObject2);
        }

        jsonObject.add("classes", jsonArray2);
        Net.toPlayer(serverPlayer, "select", jsonObject.toString());
    }

    private static void prepareChoosingPlayer(ServerPlayer serverPlayer) {
        if (serverPlayer.f_8941_.m_9290_() == GameType.SPECTATOR) {
            ServerLevel serverLevel = serverPlayer.m_284548_();
            int i = (int)Math.floor(serverPlayer.m_20185_());
            int j = (int)Math.floor(serverPlayer.m_20189_());
            serverLevel.m_6325_(i >> 4, j >> 4);
            int k = Math.max(serverLevel.m_141937_() + 1, serverLevel.m_6924_(Types.MOTION_BLOCKING_NO_LEAVES, i, j));
            MapData.Pos pos = new MapData.Pos(serverLevel.m_46472_().m_135782_().toString(), i + 0.5, k, j + 0.5, serverPlayer.m_146908_());
            teleport(serverPlayer, pos);
            serverPlayer.m_143403_(GameType.SURVIVAL);
        }
    }

    private static void spawnPlayer(ServerPlayer serverPlayer, PlayerData playerData) {
        MatchMantlePermit.beforeSpawn(serverPlayer);
        if (playerData.pendingClass != null) {
            playerData.classId = playerData.pendingClass;
            playerData.pendingClass = null;
        }

        ClassDef classDef = ClassStore.get(playerData.classId);
        if (classDef == null) {
            classDef = ClassStore.first();
        }

        serverPlayer.getPersistentData().m_128473_("shootermode_downed");
        serverPlayer.m_143403_(GameType.SURVIVAL);
        MapData.Pos pos = pickSpawn(playerData);
        ServerLevel approvedLevel=pos==null?null:level(pos.dim);
        if (pos != null) {
            teleport(serverPlayer, pos);
        }

        serverPlayer.m_21219_();
        serverPlayer.m_21153_(serverPlayer.m_21233_());
        serverPlayer.m_36324_().m_38705_(20);
        serverPlayer.m_36324_().m_38717_(20.0F);
        serverPlayer.m_20095_();
        serverPlayer.f_19789_ = 0.0F;
        serverPlayer.m_7911_(0.0F);
        if (classDef != null) {
            KitUtil.give(serverPlayer, classDef);
        }

        playerData.status = PlayerData.Status.ALIVE;
        if(pos!=null && approvedLevel!=null) MatchMantlePermit.approvedSpawn(serverPlayer,playerData,approvedLevel,pos.x,pos.y,pos.z);
        playerData.downedTicks = 0;
        playerData.invuln = Settings.integer("respawnInvuln") * 20;
        serverPlayer.m_5661_(Component.m_237113_("Класс: " + (classDef == null ? "?" : classDef.name)).m_130940_(ChatFormatting.AQUA), true);
    }

    private static MapData.Pos pickSpawn(PlayerData playerData) {
        MapData mapData = MapData.get();
        if (mode == GameManager.Mode.BR) {
            return randomBrPos(mapData);
        } else {
            List list = mapData.spawns(Math.max(0, playerData.team));
            if (list.isEmpty()) {
                return null;
            } else {
                int i = spawnCursor[Math.max(0, playerData.team)]++;
                MapData.Pos pos = (MapData.Pos)list.get(i % list.size());
                return new MapData.Pos(pos.dim, pos.x + (RNG.nextDouble() - 0.5) * 3.0, pos.y, pos.z + (RNG.nextDouble() - 0.5) * 3.0, pos.yaw);
            }
        }
    }

    private static MapData.Pos randomBrPos(MapData mapData) {
        MapData.Pos pos = mapData.brCenter;
        ServerLevel serverLevel = level(pos.dim);
        if (serverLevel == null) {
            serverLevel = server.m_129783_();
        }

        double d = Settings.get("brRadius");
        MapData.Pos pos1 = null;

        for (int i = 0; i < 25; i++) {
            double e = RNG.nextDouble() * Math.PI * 2.0;
            double f = Math.sqrt(RNG.nextDouble()) * d;
            int j = (int)Math.floor(pos.x + Math.cos(e) * f);
            int k = (int)Math.floor(pos.z + Math.sin(e) * f);
            serverLevel.m_6325_(j >> 4, k >> 4);
            int l = serverLevel.m_6924_(Types.MOTION_BLOCKING_NO_LEAVES, j, k);
            BlockState blockState = serverLevel.m_8055_(new BlockPos(j, l - 1, k));
            pos1 = new MapData.Pos(pos.dim, j + 0.5, l, k + 0.5, RNG.nextFloat() * 360.0F);
            if (blockState.m_60819_().m_76178_()) {
                return pos1;
            }
        }

        return pos1;
    }

    private static ServerLevel level(String string) {
        return server.m_129880_(ResourceKey.m_135785_(Registries.f_256858_, new ResourceLocation(string)));
    }

    public static void teleport(ServerPlayer serverPlayer, MapData.Pos pos) {
        ServerLevel serverLevel = level(pos.dim);
        if (serverLevel == null) {
            serverLevel = server.m_129783_();
        }

        serverPlayer.m_8999_(serverLevel, pos.x, pos.y, pos.z, pos.yaw, 0.0F);
        serverPlayer.m_20256_(Vec3.f_82478_);
        serverPlayer.f_19789_ = 0.0F;
    }

    private static void applyFreeze(ServerPlayer serverPlayer) {
        serverPlayer.m_7292_(new MobEffectInstance(MobEffects.f_19597_, 40, 7, false, false, false));
        serverPlayer.m_7292_(new MobEffectInstance(MobEffects.f_19603_, 40, 128, false, false, false));
    }

    private static void stashPrematch(ServerPlayer serverPlayer) {
        CompoundTag compoundTag = serverPlayer.getPersistentData();
        if (!compoundTag.m_128441_("shootermode_prematch")) {
            CompoundTag compoundTag1 = new CompoundTag();
            compoundTag1.m_128365_("inv", serverPlayer.m_150109_().m_36026_(new ListTag()));
            compoundTag1.m_128347_("x", serverPlayer.m_20185_());
            compoundTag1.m_128347_("y", serverPlayer.m_20186_());
            compoundTag1.m_128347_("z", serverPlayer.m_20189_());
            compoundTag1.m_128350_("yaw", serverPlayer.m_146908_());
            compoundTag1.m_128350_("pitch", serverPlayer.m_146909_());
            compoundTag1.m_128359_("dim", serverPlayer.m_9236_().m_46472_().m_135782_().toString());
            compoundTag1.m_128405_(
                "gm", compoundTag.m_128441_("shootermode_hold") ? compoundTag.m_128451_("shootermode_hold") : serverPlayer.f_8941_.m_9290_().m_46392_()
            );
            compoundTag.m_128473_("shootermode_hold");
            compoundTag.m_128365_("shootermode_prematch", compoundTag1);
        }
    }

    public static void restorePrematch(ServerPlayer serverPlayer) {
        CompoundTag compoundTag = serverPlayer.getPersistentData();
        compoundTag.m_128473_("shootermode_downed");
        serverPlayer.m_21219_();
        if (!compoundTag.m_128441_("shootermode_prematch")) {
            if (serverPlayer.f_8941_.m_9290_() == GameType.SPECTATOR) {
                serverPlayer.m_143403_(GameType.SURVIVAL);
            }
        } else {
            CompoundTag compoundTag1 = compoundTag.m_128469_("shootermode_prematch");
            compoundTag.m_128473_("shootermode_prematch");
            GameType gameType = GameType.m_46393_(compoundTag1.m_128451_("gm"));
            serverPlayer.m_143403_(gameType);
            serverPlayer.m_21153_(serverPlayer.m_21233_());
            serverPlayer.m_36324_().m_38705_(20);
            serverPlayer.m_20095_();
            if (Settings.bool("restoreInventory")) {
                serverPlayer.m_150109_().m_36035_(compoundTag1.m_128437_("inv", 10));
                serverPlayer.f_36095_.m_38946_();
                teleport(
                    serverPlayer,
                    new MapData.Pos(
                        compoundTag1.m_128461_("dim"),
                        compoundTag1.m_128459_("x"),
                        compoundTag1.m_128459_("y"),
                        compoundTag1.m_128459_("z"),
                        compoundTag1.m_128457_("yaw")
                    )
                );
            } else {
                serverPlayer.m_150109_().m_6211_();
            }

            MapData.Pos pos = MapData.get().lobby;
            if (pos != null) {
                teleport(serverPlayer, pos);
            }
        }
    }

    private static void setupTeams() {
        ServerScoreboard serverScoreboard = server.m_129896_();
        MapData mapData = MapData.get();

        for (int i = 0; i < 3; i++) {
            PlayerTeam playerTeam = serverScoreboard.m_83489_(TEAM_IDS[i]);
            if (playerTeam != null) {
                serverScoreboard.m_83475_(playerTeam);
            }

            PlayerTeam playerTeam1 = serverScoreboard.m_83492_(TEAM_IDS[i]);
            playerTeam1.m_83355_(i == 2 || Settings.bool("friendlyFire"));
            playerTeam1.m_83362_(true);
            playerTeam1.m_83346_(i == 2 ? Visibility.NEVER : Visibility.HIDE_FOR_OTHER_TEAMS);
            playerTeam1.m_83351_(i == 0 ? ChatFormatting.RED : (i == 1 ? ChatFormatting.BLUE : ChatFormatting.WHITE));
            playerTeam1.m_83353_(Component.m_237113_(i == 0 ? mapData.team0Name : (i == 1 ? mapData.team1Name : "Игроки")));
        }
    }

    private static void joinTeam(ServerPlayer serverPlayer, PlayerData playerData) {
        ServerScoreboard serverScoreboard = server.m_129896_();
        PlayerTeam playerTeam = serverScoreboard.m_83489_(TEAM_IDS[playerData.team < 0 ? 2 : playerData.team]);
        if (playerTeam != null) {
            serverScoreboard.m_6546_(serverPlayer.m_6302_(), playerTeam);
        }
    }

    private static void leaveTeam(ServerPlayer serverPlayer) {
        ServerScoreboard serverScoreboard = server.m_129896_();
        PlayerTeam playerTeam = serverScoreboard.m_83500_(serverPlayer.m_6302_());
        if (playerTeam != null && playerTeam.m_5758_().startsWith("sm_")) {
            serverScoreboard.m_6519_(serverPlayer.m_6302_(), playerTeam);
        }
    }

    private static void removeTeams() {
        ServerScoreboard serverScoreboard = server.m_129896_();

        for (String string : TEAM_IDS) {
            PlayerTeam playerTeam = serverScoreboard.m_83489_(string);
            if (playerTeam != null) {
                serverScoreboard.m_83475_(playerTeam);
            }
        }
    }

    public static void tick() {
        if (state != GameManager.State.IDLE && server != null) {
            tick++;
            switch (state) {
                case JOINING:
                    phaseTicks--;
                    if (tick % 20L == 0L) {
                        sendSelectAll();
                        boolean bl = true;

                        for (PlayerData playerData2 : players.values()) {
                            if (playerData2.status == PlayerData.Status.CHOOSING && !playerData2.chose && player(playerData2.id) != null) {
                                bl = false;
                            }
                        }

                        if (bl && phaseTicks > 60) {
                            phaseTicks = 60;
                            broadcast(Component.m_237113_("Все выбрали — старт через 3 секунды.").m_130940_(ChatFormatting.GRAY));
                        }
                    }

                    if (phaseTicks <= 0) {
                        beginCountdown();
                    }
                    break;
                case COUNTDOWN:
                    phaseTicks--;
                    if (phaseTicks % 10 == 0) {
                        for (PlayerData playerData : players.values()) {
                            ServerPlayer serverPlayer = player(playerData.id);
                            if (serverPlayer != null && playerData.status == PlayerData.Status.ALIVE) {
                                applyFreeze(serverPlayer);
                            }
                        }
                    }

                    if (phaseTicks > 0 && phaseTicks % 20 == 0 && phaseTicks <= 100) {
                        int i = phaseTicks / 20;

                        for (PlayerData playerData1 : players.values()) {
                            ServerPlayer serverPlayer1 = player(playerData1.id);
                            if (serverPlayer1 != null) {
                                title(serverPlayer1, Component.m_237113_(String.valueOf(i)).m_130940_(ChatFormatting.YELLOW), Component.m_237119_());
                            }
                        }
                    }

                    if (phaseTicks <= 0) {
                        startRound();
                    }
                    break;
                case RUNNING:
                    tickRunning();
                    break;
                case ENDING:
                    phaseTicks--;
                    if (phaseTicks <= 0) {
                        cleanup(true);
                    }
            }

            if (state != GameManager.State.RUNNING && state != GameManager.State.IDLE && tick % 10L == 0L) {
                sendHud();
            }
        }
    }

    private static void tickRunning() {
        roundTicks--;

        for (PlayerData playerData : players.values()) {
            ServerPlayer serverPlayer = player(playerData.id);
            if (serverPlayer != null) {
                switch (playerData.status) {
                    case ALIVE:
                        if (playerData.invuln > 0) {
                            playerData.invuln--;
                        }
                        break;
                    case DOWNED:
                        tickDowned(serverPlayer, playerData);
                        break;
                    case DEAD:
                        if (playerData.respawnTicks > 0 && --playerData.respawnTicks == 0) {
                            respawn(serverPlayer, playerData);
                        }
                }
            }
        }

        revives.values().removeIf(revive -> tick - revive.last > 8L);
        if (tick % 10L == 0L) {
            if (mode == GameManager.Mode.CAPTURE) {
                updateCaptures();
            }

            sendHud();
        }

        if (tick % 5L == 0L) {
            sendRadar();
        }

        if (tick % 20L == 0L) {
            if (mode == GameManager.Mode.CAPTURE) {
                for (GameManager.Cap cap : caps) {
                    if (cap.owner >= 0) {
                        score[cap.owner]++;
                    }
                }
            }

            checkWin();
        }
    }

    public static boolean downedAllowed() {
        return mode == GameManager.Mode.BR ? Settings.bool("brDowned") : Settings.bool("downedEnabled");
    }

    private static void fillKiller(PlayerData playerData, DamageSource damageSource) {
        Entity entity = damageSource == null ? null : damageSource.m_7639_();
        playerData.downSource = damageSource;
        playerData.downer = entity == null ? null : entity.m_20148_();
        playerData.downerName = entity == null ? null : entity.m_7755_().getString();
        playerData.downWeapon = null;
        if (entity instanceof LivingEntity livingEntity && !livingEntity.m_21205_().m_41619_()) {
            playerData.downWeapon = livingEntity.m_21205_().m_41786_().getString();
        }
    }

    public static void goDown(ServerPlayer serverPlayer, PlayerData playerData, DamageSource damageSource) {
        fillKiller(playerData, damageSource);
        playerData.status = PlayerData.Status.DOWNED;
        playerData.downedTicks = Settings.integer("downedTime") * 20;
        serverPlayer.m_8127_();
        serverPlayer.getPersistentData().m_128365_("shootermode_downed", serverPlayer.m_150109_().m_36026_(new ListTag()));
        serverPlayer.m_150109_().m_6211_();
        serverPlayer.f_36095_.m_38946_();
        serverPlayer.m_21153_(Math.min(serverPlayer.m_21233_(), 4.0F));
        serverPlayer.m_7911_(0.0F);
        serverPlayer.m_20095_();
        applyDownedEffects(serverPlayer);
        title(serverPlayer, Component.m_237113_("Вы без сознания").m_130940_(ChatFormatting.RED), Component.m_237113_("Ждите медика"));
        teamMessage(playerData.team, Component.m_237113_(playerData.name + " без сознания!").m_130940_(ChatFormatting.RED), playerData.id);
    }

    private static void applyDownedEffects(ServerPlayer serverPlayer) {
        serverPlayer.m_7292_(new MobEffectInstance(MobEffects.f_19597_, 40, 7, false, false, false));
        serverPlayer.m_7292_(new MobEffectInstance(MobEffects.f_19603_, 40, 128, false, false, false));
        serverPlayer.m_7292_(new MobEffectInstance(MobEffects.f_19606_, 40, 0, false, false, false));
    }

    private static void tickDowned(ServerPlayer serverPlayer, PlayerData playerData) {
        playerData.downedTicks--;
        if (tick % 10L == 0L) {
            applyDownedEffects(serverPlayer);
        }

        serverPlayer.m_6858_(false);
        if (serverPlayer.m_20089_() != Pose.SWIMMING) {
            serverPlayer.m_20124_(Pose.SWIMMING);
        }

        if (playerData.downedTicks <= 0) {
            realDeath(serverPlayer, playerData, playerData.downSource);
        }
    }

    public static void revive(ServerPlayer serverPlayer, PlayerData playerData, ServerPlayer serverPlayer1) {
        CompoundTag compoundTag = serverPlayer.getPersistentData();
        serverPlayer.m_150109_().m_36035_(compoundTag.m_128437_("shootermode_downed", 10));
        compoundTag.m_128473_("shootermode_downed");
        serverPlayer.f_36095_.m_38946_();
        serverPlayer.m_21195_(MobEffects.f_19597_);
        serverPlayer.m_21195_(MobEffects.f_19603_);
        serverPlayer.m_21195_(MobEffects.f_19606_);
        serverPlayer.m_21153_((float)Math.min((double)serverPlayer.m_21233_(), Settings.get("reviveHealth")));
        playerData.status = PlayerData.Status.ALIVE;
        playerData.downedTicks = 0;
        playerData.invuln = 40;
        playerData.downSource = null;
        title(serverPlayer, Component.m_237113_("Вас подняли").m_130940_(ChatFormatting.GREEN), Component.m_237113_(serverPlayer1.m_7755_().getString()));
        serverPlayer1.m_5661_(Component.m_237113_("Вы подняли " + playerData.name).m_130940_(ChatFormatting.GREEN), true);
        Net.toPlayer(serverPlayer, "revive", "{\"p\":-1}");
        Net.toPlayer(serverPlayer1, "revive", "{\"p\":-1}");
    }

    public static void realDeath(ServerPlayer serverPlayer, PlayerData playerData, DamageSource damageSource) {
        if (playerData.status != PlayerData.Status.DOWNED) {
            fillKiller(playerData, damageSource);
        }

        serverPlayer.getPersistentData().m_128473_("shootermode_downed");
        serverPlayer.m_150109_().m_6211_();
        serverPlayer.m_21219_();
        playerData.deaths++;
        PlayerData playerData1 = playerData.downer == null ? null : players.get(playerData.downer);
        if (playerData1 != null && playerData1 != playerData && (playerData1.team != playerData.team || playerData1.team < 0)) {
            playerData1.kills++;
            if (mode == GameManager.Mode.TDM && playerData1.team >= 0 && playerData1.team < score.length) {
                score[playerData1.team]++;
            }
        }

        killFeed(playerData, playerData1);
        boolean bl = canRespawn(playerData);
        if (bl) {
            consumeRespawn(playerData);
        }

        serverPlayer.m_21153_(serverPlayer.m_21233_());
        serverPlayer.m_143403_(GameType.SPECTATOR);
        if (bl) {
            playerData.status = PlayerData.Status.DEAD;
            playerData.respawnTicks = Math.max(1, Settings.integer("respawnDelay") * 20);
            int i = respawnsLeft(playerData);
            title(
                serverPlayer,
                Component.m_237113_("Вы погибли").m_130940_(ChatFormatting.DARK_RED),
                Component.m_237113_("Возрождение через " + Settings.integer("respawnDelay") + " с" + (i >= 0 ? " (осталось возрождений: " + i + ")" : ""))
            );
            if (Settings.bool("allowClassChange")) {
                sendSelect(serverPlayer, playerData, "respawn");
            }
        } else {
            playerData.status = PlayerData.Status.OUT;
            boolean bl1 = isTeamMode() && Settings.integer("respawnLimit") > 0 && playerData.respawns >= Settings.integer("respawnLimit");
            title(
                serverPlayer,
                Component.m_237113_("Вы выбыли").m_130940_(ChatFormatting.DARK_RED),
                Component.m_237113_(bl1 ? "Возрождения закончились — вы наблюдатель" : "Наблюдайте за боем")
            );
        }

        playerData.downSource = null;
    }

    private static boolean canRespawn(PlayerData playerData) {
        if (mode != GameManager.Mode.TDM && mode != GameManager.Mode.CAPTURE) {
            return false;
        } else {
            int i = Settings.integer("respawnLimit");
            return i > 0 && playerData.respawns >= i
                ? false
                : mode != GameManager.Mode.TDM || playerData.team < 0 || Settings.integer("tdmTickets") <= 0 || tickets[playerData.team] > 0;
        }
    }

    private static void consumeRespawn(PlayerData playerData) {
        playerData.respawns++;
        if (mode == GameManager.Mode.TDM && playerData.team >= 0 && Settings.integer("tdmTickets") > 0) {
            tickets[playerData.team]--;
        }
    }

    public static int respawnsLeft(PlayerData playerData) {
        int i = Settings.integer("respawnLimit");
        return i <= 0 ? -1 : Math.max(0, i - playerData.respawns);
    }

    private static void respawn(ServerPlayer serverPlayer, PlayerData playerData) {
        Net.toPlayer(serverPlayer, "select", "{\"close\":true}");
        spawnPlayer(serverPlayer, playerData);
    }

    private static void killFeed(PlayerData playerData, PlayerData playerData1) {
        ChatFormatting chatFormatting = teamColor(playerData.team);
        MutableComponent mutableComponent;
        if (playerData.downerName != null) {
            ChatFormatting chatFormatting1 = playerData1 != null ? teamColor(playerData1.team) : ChatFormatting.GRAY;
            mutableComponent = Component.m_237113_(playerData.downerName).m_130940_(chatFormatting1);
            if (playerData.downWeapon != null) {
                mutableComponent.m_7220_(Component.m_237113_(" [" + playerData.downWeapon + "]").m_130940_(ChatFormatting.GRAY));
            }

            mutableComponent.m_7220_(Component.m_237113_(" ➜ ").m_130940_(ChatFormatting.WHITE));
        } else {
            mutableComponent = Component.m_237113_("☠ ").m_130940_(ChatFormatting.WHITE);
        }

        mutableComponent.m_7220_(Component.m_237113_(playerData.name).m_130940_(chatFormatting));
        broadcast(mutableComponent);
    }

    private static ChatFormatting teamColor(int i) {
        return i == 0 ? ChatFormatting.RED : (i == 1 ? ChatFormatting.BLUE : ChatFormatting.WHITE);
    }

    public static void onReviveHold(ServerPlayer serverPlayer, JsonObject jsonObject) {
        if (state == GameManager.State.RUNNING && jsonObject.has("t")) {
            PlayerData playerData = players.get(serverPlayer.m_20148_());
            if (playerData != null && playerData.status == PlayerData.Status.ALIVE && playerData.team >= 0) {
                ClassDef classDef = ClassStore.get(playerData.classId);
                if (Settings.bool("reviveAnyClass") || classDef != null && classDef.canRevive) {
                    UUID uUID;
                    try {
                        uUID = UUID.fromString(jsonObject.get("t").getAsString());
                    } catch (IllegalArgumentException illegalArgumentException) {
                        return;
                    }

                    PlayerData playerData1 = players.get(uUID);
                    ServerPlayer serverPlayer1 = player(uUID);
                    if (playerData1 != null && serverPlayer1 != null && playerData1.status == PlayerData.Status.DOWNED && playerData1.team == playerData.team) {
                        if (!(serverPlayer.m_20280_(serverPlayer1) > 16.0)) {
                            GameManager.Revive revive = revives.get(serverPlayer.m_20148_());
                            if (revive == null || !revive.target.equals(uUID) || tick - revive.last > 6L) {
                                revive = new GameManager.Revive(uUID, tick);
                                revives.put(serverPlayer.m_20148_(), revive);
                            }

                            revive.last = tick;
                            double d = Math.max(4.0, Settings.get("reviveTime") * 20.0);
                            double e = (tick - revive.start) / d;
                            if (e >= 1.0) {
                                revives.remove(serverPlayer.m_20148_());
                                revive(serverPlayer1, playerData1, serverPlayer);
                            } else {
                                if (tick % 2L == 0L) {
                                    String string = "{\"p\":"
                                        + String.format(Locale.ROOT, "%.3f", e)
                                        + ",\"n\":\""
                                        + playerData1.name.replace("\"", "")
                                        + "\"}";
                                    Net.toPlayer(serverPlayer, "revive", string);
                                    Net.toPlayer(serverPlayer1, "revive", "{\"p\":" + String.format(Locale.ROOT, "%.3f", e) + ",\"n\":\"\"}");
                                }
                            }
                        }
                    }
                } else {
                    serverPlayer.m_5661_(Component.m_237113_("Поднимать могут только медики.").m_130940_(ChatFormatting.RED), true);
                }
            }
        }
    }

    private static void updateCaptures() {
        double d = 100.0 / (Math.max(1, Settings.integer("capTime")) * 2.0);

        for (GameManager.Cap cap : caps) {
            int[] i = new int[2];

            for (PlayerData playerData : players.values()) {
                if (playerData.status == PlayerData.Status.ALIVE && playerData.team >= 0) {
                    ServerPlayer serverPlayer = player(playerData.id);
                    if (serverPlayer != null
                        && serverPlayer.m_9236_().m_46472_().m_135782_().toString().equals(cap.pos.dim)
                        && Math.hypot(serverPlayer.m_20185_() - cap.pos.x, serverPlayer.m_20189_() - cap.pos.z) <= cap.radius
                        && Math.abs(serverPlayer.m_20186_() - cap.pos.y) <= Math.max(8.0, cap.radius)) {
                        i[playerData.team]++;
                    }
                }
            }

            cap.contested = i[0] > 0 && i[1] > 0;
            int j = cap.owner;
            if (i[0] > 0 && i[1] == 0) {
                cap.progress = Math.min(100.0, cap.progress + d * Math.min(2.5, 1.0 + 0.5 * (i[0] - 1)));
            } else if (i[1] > 0 && i[0] == 0) {
                cap.progress = Math.max(-100.0, cap.progress - d * Math.min(2.5, 1.0 + 0.5 * (i[1] - 1)));
            }

            if (cap.progress >= 100.0) {
                cap.owner = 0;
            } else if (cap.progress <= -100.0) {
                cap.owner = 1;
            } else if (cap.owner == 0 && cap.progress <= 0.0) {
                cap.owner = -1;
            } else if (cap.owner == 1 && cap.progress >= 0.0) {
                cap.owner = -1;
            }

            if (cap.owner != j) {
                MapData mapData = MapData.get();
                if (cap.owner >= 0) {
                    broadcast(
                        Component.m_237113_("Точка " + cap.name + " захвачена: " + (cap.owner == 0 ? mapData.team0Name : mapData.team1Name))
                            .m_130940_(teamColor(cap.owner))
                    );
                } else {
                    broadcast(Component.m_237113_("Точка " + cap.name + " нейтральна").m_130940_(ChatFormatting.GRAY));
                }
            }
        }
    }

    private static int living(int i) {
        int j = 0;

        for (PlayerData playerData : players.values()) {
            if (playerData.team == i && (playerData.living() || playerData.status == PlayerData.Status.DEAD && playerData.respawnTicks > 0)) {
                j++;
            }
        }

        return j;
    }

    private static int livingAll() {
        int i = 0;

        for (PlayerData playerData : players.values()) {
            if (playerData.living()) {
                i++;
            }
        }

        return i;
    }

    private static void checkWin() {
        if (state == GameManager.State.RUNNING) {
            boolean bl = Settings.bool("testMode");
            MapData mapData = MapData.get();
            if (roundTicks <= 0) {
                timeUp();
            } else {
                switch (mode) {
                    case TDM:
                        if (bl) {
                            return;
                        }

                        int k = living(0);
                        int l = living(1);
                        if (k == 0 || l == 0) {
                            endTdmByKills();
                        }
                        break;
                    case CAPTURE:
                        int j = Settings.integer("capTarget");
                        if (score[0] >= j && score[1] >= j) {
                            end(Component.m_237113_("Ничья").m_130940_(ChatFormatting.YELLOW));
                        } else if (score[0] >= j) {
                            endTeam(0);
                        } else if (score[1] >= j) {
                            endTeam(1);
                        }
                        break;
                    case BR:
                        if (bl) {
                            return;
                        }

                        int i = livingAll();
                        if (i <= 1) {
                            PlayerData playerData = null;

                            for (PlayerData playerData1 : players.values()) {
                                if (playerData1.living()) {
                                    playerData = playerData1;
                                }
                            }

                            if (playerData == null) {
                                end(Component.m_237113_("Ничья").m_130940_(ChatFormatting.YELLOW));
                            } else {
                                end(Component.m_237113_("Победил " + playerData.name).m_130940_(ChatFormatting.GOLD));
                            }
                        }
                }
            }
        }
    }

    private static void timeUp() {
        MapData mapData = MapData.get();
        switch (mode) {
            case TDM:
                endTdmByKills();
                break;
            case CAPTURE:
                if (score[0] > score[1]) {
                    endTeam(0);
                } else if (score[1] > score[0]) {
                    endTeam(1);
                } else {
                    end(Component.m_237113_("Время вышло — ничья").m_130940_(ChatFormatting.YELLOW));
                }
                break;
            case BR:
                PlayerData playerData = null;
                boolean bl = false;

                for (PlayerData playerData1 : players.values()) {
                    if (playerData1.living()) {
                        if (playerData == null || playerData1.kills > playerData.kills) {
                            playerData = playerData1;
                            bl = false;
                        } else if (playerData1.kills == playerData.kills) {
                            bl = true;
                        }
                    }
                }

                if (playerData != null && !bl) {
                    end(Component.m_237113_("Победил " + playerData.name).m_130940_(ChatFormatting.GOLD));
                } else {
                    end(Component.m_237113_("Время вышло — ничья").m_130940_(ChatFormatting.YELLOW));
                }
        }
    }

    private static void endTdmByKills() {
        if (score[0] > score[1]) {
            endTeam(0);
        } else if (score[1] > score[0]) {
            endTeam(1);
        } else {
            end(Component.m_237113_("Ничья по убийствам: " + score[0] + " : " + score[1]).m_130940_(ChatFormatting.YELLOW));
        }
    }

    private static void endTeam(int i) {
        MapData mapData = MapData.get();
        end(Component.m_237113_("Победа: " + (i == 0 ? mapData.team0Name : mapData.team1Name)).m_130944_(teamColor(i), ChatFormatting.BOLD));
    }

    private static void end(Component component) {
        MatchMantlePermit.endRound();
        state = GameManager.State.ENDING;
        MapRestore.beginRestore();
        phaseTicks = 200;

        for (PlayerData playerData : players.values()) {
            ServerPlayer serverPlayer = player(playerData.id);
            if (serverPlayer != null) {
                MatchNoticeSend.sendEnding(serverPlayer, component, Component.m_237113_("Возврат через 10 секунд"));
                if (playerData.status == PlayerData.Status.ALIVE) {
                    playerData.invuln = 400;
                }
            }
        }

        broadcast(component);
        broadcast(Component.m_237113_("—— Итоги ——").m_130940_(ChatFormatting.GOLD));
        var arrayList = new ArrayList<>(players.values());
        arrayList.sort((playerData2, playerData3) -> Integer.compare(playerData3.kills, playerData2.kills));

        for (PlayerData playerData1 : arrayList) {
            if (playerData1.status != PlayerData.Status.SPECTATOR) {
                broadcast(
                    Component.m_237113_(playerData1.name + ": убийств " + playerData1.kills + ", смертей " + playerData1.deaths)
                        .m_130940_(teamColor(playerData1.team))
                );
            }
        }

        if (mode == GameManager.Mode.TDM) {
            broadcast(Component.m_237113_("Убийства команд: " + score[0] + " : " + score[1]).m_130940_(ChatFormatting.GRAY));
        }

        if (mode == GameManager.Mode.CAPTURE) {
            broadcast(Component.m_237113_("Очки: " + score[0] + " : " + score[1]).m_130940_(ChatFormatting.GRAY));
        }
    }

    private static void cleanup() {
        cleanup(false);
    }

    private static void cleanup(boolean bl) {
        MapRestore.beginRestore();
        revertBorder();

        for (PlayerData playerData : players.values()) {
            ServerPlayer serverPlayer = player(playerData.id);
            if (serverPlayer != null) {
                Net.toPlayer(serverPlayer, "select", "{\"close\":true}");
                leaveTeam(serverPlayer);
                restorePrematch(serverPlayer);
                if (bl && Settings.bool("spectateAfter")) {
                    holdPlayer(serverPlayer);
                }
            }
        }

        MatchMantlePermit.endRound();
        removeTeams();
        players.clear();
        caps.clear();
        revives.clear();
        state = GameManager.State.IDLE;
        if (server != null) {
            for (ServerPlayer serverPlayer1 : server.m_6846_().m_11314_()) {
                Net.toPlayer(serverPlayer1, "hud", "{\"st\":\"IDLE\"}");
            }
        }
    }

    private static void holdPlayer(ServerPlayer serverPlayer) {
        CompoundTag compoundTag = serverPlayer.getPersistentData();
        if (!compoundTag.m_128441_("shootermode_hold")) {
            compoundTag.m_128405_("shootermode_hold", serverPlayer.f_8941_.m_9290_().m_46392_());
        }

        serverPlayer.m_143403_(GameType.SPECTATOR);
        holdActive = true;
        serverPlayer.m_5661_(
            Component.m_237113_("Матч окончен. Вы наблюдатель, пока администратор не запустит следующий.").m_130940_(ChatFormatting.YELLOW), false
        );
    }

    private static boolean releasePlayer(ServerPlayer serverPlayer) {
        CompoundTag compoundTag = serverPlayer.getPersistentData();
        if (!compoundTag.m_128441_("shootermode_hold")) {
            return false;
        } else {
            GameType gameType = GameType.m_46393_(compoundTag.m_128451_("shootermode_hold"));
            compoundTag.m_128473_("shootermode_hold");
            serverPlayer.m_143403_(gameType);
            return true;
        }
    }

    public static int releaseHeld() {
        holdActive = false;
        if (server == null) {
            return 0;
        } else {
            int i = 0;

            for (ServerPlayer serverPlayer : server.m_6846_().m_11314_()) {
                if (releasePlayer(serverPlayer)) {
                    i++;
                    FieldNoticeServer.successMessage(serverPlayer, Component.m_237113_("Вы снова в игре.").m_130940_(ChatFormatting.GREEN), false);
                }
            }

            return i;
        }
    }

    public static void releaseForSurvival(ServerPlayer serverPlayer) {
        holdActive = false;
        if (serverPlayer != null) {
            serverPlayer.getPersistentData().m_128473_("shootermode_hold");
        }

        MinecraftServer minecraftServer = serverPlayer == null ? server : serverPlayer.m_284548_().m_7654_();
        if (minecraftServer != null) {
            for (ServerPlayer serverPlayer1 : minecraftServer.m_6846_().m_11314_()) {
                if (serverPlayer1 != serverPlayer) {
                    releasePlayer(serverPlayer1);
                }
            }
        }
    }

    public static boolean holding() {
        return holdActive;
    }

    public static void shutdown() {
        if (state != GameManager.State.IDLE) {
            cleanup();
        }

        MapRestore.finishNow();
    }

    private static void applyBorder() {
        MapData mapData = MapData.get();
        ServerLevel serverLevel = level(mapData.brCenter.dim);
        if (serverLevel == null) {
            serverLevel = server.m_129783_();
        }

        WorldBorder worldBorder = serverLevel.m_6857_();
        if (!borderApplied) {
            mapData.borderDim = serverLevel.m_46472_().m_135782_().toString();
            mapData.borderBackup = new double[]{worldBorder.m_6347_(), worldBorder.m_6345_(), worldBorder.m_61959_()};
            MapData.save();
        }

        borderApplied = true;
        double d = Settings.get("brRadius");
        worldBorder.m_61949_(mapData.brCenter.x, mapData.brCenter.z);
        worldBorder.m_61917_(d * 2.0);
        worldBorder.m_61947_(1.0);
        worldBorder.m_61939_(0.0);
        shrinkScheduledAt = tick + Settings.integer("brBorderDelay") * 20L;
        broadcast(Component.m_237113_("Зона битвы активна. Сужение начнётся через " + Settings.integer("brBorderDelay") + " с.").m_130940_(ChatFormatting.GOLD));
    }

    private static void revertBorder() {
        MapData mapData = MapData.get();
        if (mapData.borderBackup != null && server != null) {
            ServerLevel serverLevel = level(mapData.borderDim == null ? "minecraft:overworld" : mapData.borderDim);
            if (serverLevel != null) {
                WorldBorder worldBorder = serverLevel.m_6857_();
                worldBorder.m_61949_(mapData.borderBackup[0], mapData.borderBackup[1]);
                worldBorder.m_61917_(mapData.borderBackup[2]);
                worldBorder.m_61947_(0.2);
                worldBorder.m_61939_(5.0);
            }

            mapData.borderBackup = null;
            mapData.borderDim = null;
            MapData.save();
            borderApplied = false;
            shrinkScheduledAt = -1L;
        } else {
            borderApplied = false;
        }
    }

    public static void recoverBorder() {
        MapData mapData = MapData.get();
        if (mapData.borderBackup != null) {
            revertBorder();
        }
    }

    private static void tickBorder() {
        if (borderApplied && shrinkScheduledAt >= 0L && tick >= shrinkScheduledAt) {
            MapData mapData = MapData.get();
            ServerLevel serverLevel = level(mapData.brCenter.dim);
            if (serverLevel == null) {
                serverLevel = server.m_129783_();
            }

            double d = Settings.get("brRadius");
            double e = Settings.get("brBorderEnd");
            serverLevel.m_6857_().m_61919_(d * 2.0, e * 2.0, Settings.integer("brBorderTime") * 1000L);
            shrinkScheduledAt = -1L;
            broadcast(Component.m_237113_("Зона сужается!").m_130940_(ChatFormatting.RED));
        }
    }

    public static void onLogin(ServerPlayer serverPlayer) {
        CompoundTag compoundTag = serverPlayer.getPersistentData();
        if (state == GameManager.State.IDLE) {
            if (compoundTag.m_128441_("shootermode_prematch") || compoundTag.m_128441_("shootermode_downed")) {
                restorePrematch(serverPlayer);
            }

            if (compoundTag.m_128441_("shootermode_hold") && !holdActive) {
                releasePlayer(serverPlayer);
            } else if (holdActive && Settings.bool("spectateAfter")) {
                holdPlayer(serverPlayer);
            }
        } else {
            PlayerData playerData = players.get(serverPlayer.m_20148_());
            if (playerData != null) {
                playerData.name = serverPlayer.m_36316_().getName();
                if (playerData.status == PlayerData.Status.OFFLINE) {
                    playerData.status = PlayerData.Status.DEAD;
                    if (compoundTag.m_128441_("shootermode_downed")) {
                        serverPlayer.m_150109_().m_36035_(compoundTag.m_128437_("shootermode_downed", 10));
                        compoundTag.m_128473_("shootermode_downed");
                    }

                    boolean bl = canRespawn(playerData);
                    if (bl) {
                        consumeRespawn(playerData);
                        playerData.respawnTicks = Math.max(1, Settings.integer("respawnDelay") * 20);
                        serverPlayer.m_143403_(GameType.SPECTATOR);
                    } else {
                        playerData.status = PlayerData.Status.OUT;
                        serverPlayer.m_143403_(GameType.SPECTATOR);
                    }

                    joinTeam(serverPlayer, playerData);
                } else if (playerData.status == PlayerData.Status.CHOOSING) {
                    sendSelect(serverPlayer, playerData, state == GameManager.State.JOINING ? "join" : "late");
                } else {
                    joinTeam(serverPlayer, playerData);
                }
            } else {
                playerData = new PlayerData(serverPlayer.m_20148_(), serverPlayer.m_36316_().getName());
                players.put(serverPlayer.m_20148_(), playerData);
                if (mode == GameManager.Mode.BR && state != GameManager.State.JOINING) {
                    playerData.status = PlayerData.Status.SPECTATOR;
                    playerData.chose = true;
                    stashPrematch(serverPlayer);
                    serverPlayer.m_143403_(GameType.SPECTATOR);
                    serverPlayer.m_5661_(Component.m_237113_("Битва уже идёт — вы наблюдатель."), false);
                } else {
                    sendSelect(serverPlayer, playerData, state == GameManager.State.JOINING ? "join" : "late");
                }
            }
        }
    }

    public static void onLogout(ServerPlayer serverPlayer) {
        PlayerData playerData = players.get(serverPlayer.m_20148_());
        if (playerData != null && state != GameManager.State.IDLE) {
            revives.remove(serverPlayer.m_20148_());
            if (playerData.status == PlayerData.Status.ALIVE || playerData.status == PlayerData.Status.DOWNED || playerData.status == PlayerData.Status.DEAD) {
                playerData.status = PlayerData.Status.OFFLINE;
            }

            leaveTeam(serverPlayer);
        }
    }

    private static void sendHud() {
        MapData mapData = MapData.get();
        int[] i = new int[2];

        for (PlayerData playerData : players.values()) {
            if (playerData.living() && playerData.team >= 0) {
                i[playerData.team]++;
            }
        }

        if (mode == GameManager.Mode.BR) {
            tickBorder();
        }

        JsonObject jsonObject2 = new JsonObject();
        jsonObject2.addProperty("st", state.name());
        jsonObject2.addProperty("mode", mode.id);
        int k = state == GameManager.State.RUNNING ? roundTicks / 20 : phaseTicks / 20;
        jsonObject2.addProperty("t", Math.max(0, k));
        JsonArray jsonArray = new JsonArray();
        jsonArray.add(score[0]);
        jsonArray.add(score[1]);
        jsonObject2.add("sc", jsonArray);
        JsonArray jsonArray1 = new JsonArray();
        jsonArray1.add(tickets[0]);
        jsonArray1.add(tickets[1]);
        jsonObject2.add("tk", jsonArray1);
        JsonArray jsonArray2 = new JsonArray();
        jsonArray2.add(i[0]);
        jsonArray2.add(i[1]);
        jsonObject2.add("al", jsonArray2);
        jsonObject2.addProperty("alt", livingAll());
        jsonObject2.addProperty("tdm", Settings.integer("tdmTickets"));
        jsonObject2.addProperty("cap", Settings.integer("capTarget"));
        JsonArray jsonArray3 = new JsonArray();
        jsonArray3.add(mapData.team0Name);
        jsonArray3.add(mapData.team1Name);
        jsonObject2.add("names", jsonArray3);
        JsonArray jsonArray4 = new JsonArray();
        jsonArray4.add(mapData.team0Color);
        jsonArray4.add(mapData.team1Color);
        jsonObject2.add("colors", jsonArray4);
        JsonArray jsonArray5 = new JsonArray();

        for (GameManager.Cap cap : caps) {
            JsonObject jsonObject = new JsonObject();
            jsonObject.addProperty("n", cap.name);
            jsonObject.addProperty("x", cap.pos.x);
            jsonObject.addProperty("y", cap.pos.y);
            jsonObject.addProperty("z", cap.pos.z);
            jsonObject.addProperty("r", cap.radius);
            jsonObject.addProperty("color", cap.color);
            jsonObject.addProperty("o", cap.owner);
            jsonObject.addProperty("p", Math.round(cap.progress * 10.0) / 10.0);
            jsonObject.addProperty("c", cap.contested);
            jsonObject.addProperty("dim", cap.pos.dim);
            jsonArray5.add(jsonObject);
        }

        jsonObject2.add("caps", jsonArray5);
        if (mode == GameManager.Mode.BR && borderApplied && mapData.brCenter != null) {
            ServerLevel serverLevel = level(mapData.brCenter.dim);
            if (serverLevel != null) {
                WorldBorder worldBorder = serverLevel.m_6857_();
                JsonObject jsonObject3 = new JsonObject();
                jsonObject3.addProperty("x", worldBorder.m_6347_());
                jsonObject3.addProperty("z", worldBorder.m_6345_());
                jsonObject3.addProperty("r", worldBorder.m_61959_() / 2.0);
                jsonObject2.add("zone", jsonObject3);
            }
        }

        for (PlayerData playerData1 : players.values()) {
            ServerPlayer serverPlayer = player(playerData1.id);
            if (serverPlayer != null) {
                JsonObject jsonObject1 = jsonObject2.deepCopy();
                jsonObject1.addProperty("team", playerData1.team);
                jsonObject1.addProperty("stat", playerData1.status.name());
                int j = playerData1.status == PlayerData.Status.DOWNED
                    ? playerData1.downedTicks / 20 + 1
                    : (playerData1.status == PlayerData.Status.DEAD ? playerData1.respawnTicks / 20 + 1 : 0);
                jsonObject1.addProperty("self", j);
                jsonObject1.addProperty("k", playerData1.kills);
                jsonObject1.addProperty("d", playerData1.deaths);
                ClassDef classDef = ClassStore.get(playerData1.classId);
                jsonObject1.addProperty("rl", respawnsLeft(playerData1));
                jsonObject1.addProperty("rev", classDef != null && classDef.canRevive || Settings.bool("reviveAnyClass"));
                Net.toPlayer(serverPlayer, "hud", jsonObject1.toString());
            }
        }
    }

    private static void sendRadar() {
        boolean bl = Settings.bool("radarEnabled") && isTeamMode();

        for (PlayerData playerData : players.values()) {
            ServerPlayer serverPlayer = player(playerData.id);
            if (serverPlayer != null) {
                JsonObject jsonObject = new JsonObject();
                JsonArray jsonArray = new JsonArray();
                JsonArray jsonArray1 = new JsonArray();
                if (playerData.team >= 0 && playerData.living() && isTeamMode()) {
                    String string = serverPlayer.m_9236_().m_46472_().m_135782_().toString();

                    for (PlayerData playerData1 : players.values()) {
                        if (playerData1 != playerData && playerData1.team == playerData.team && playerData1.living()) {
                            ServerPlayer serverPlayer1 = player(playerData1.id);
                            if (serverPlayer1 != null && serverPlayer1.m_9236_().m_46472_().m_135782_().toString().equals(string)) {
                                JsonObject jsonObject1 = new JsonObject();
                                jsonObject1.addProperty("n", playerData1.name);
                                jsonObject1.addProperty("u", playerData1.id.toString());
                                jsonObject1.addProperty("x", Math.round(serverPlayer1.m_20185_() * 10.0) / 10.0);
                                jsonObject1.addProperty("y", Math.round(serverPlayer1.m_20186_() * 10.0) / 10.0);
                                jsonObject1.addProperty("z", Math.round(serverPlayer1.m_20189_() * 10.0) / 10.0);
                                boolean bl1 = playerData1.status == PlayerData.Status.DOWNED;
                                jsonObject1.addProperty("d", bl1 ? 1 : 0);
                                if (bl) {
                                    jsonArray.add(jsonObject1);
                                }

                                if (bl1) {
                                    jsonArray1.add(jsonObject1);
                                }
                            }
                        }
                    }
                }

                jsonObject.add("m", jsonArray);
                jsonObject.add("dn", jsonArray1);
                Net.toPlayer(serverPlayer, "radar", jsonObject.toString());
            }
        }
    }

    public static boolean inSpawnProtection(ServerPlayer serverPlayer, PlayerData playerData) {
        int i = Settings.integer("spawnProtect");
        if (i > 0 && playerData.team >= 0 && mode != GameManager.Mode.BR) {
            String string = serverPlayer.m_9236_().m_46472_().m_135782_().toString();

            for (MapData.Pos pos : MapData.get().spawns(playerData.team)) {
                if (pos.dim.equals(string) && serverPlayer.m_20275_(pos.x, pos.y, pos.z) <= (double)i * i) {
                    return true;
                }
            }

            return false;
        } else {
            return false;
        }
    }

    public static boolean isEnemy(PlayerData playerData, PlayerData playerData1) {
        return playerData != playerData1 && (playerData.team < 0 || playerData1.team < 0 || playerData.team != playerData1.team);
    }

    public static ServerPlayer player(UUID uUID) {
        return server == null ? null : server.m_6846_().m_11259_(uUID);
    }

    public static void broadcast(Component component) {
        if (server != null) {
            for (ServerPlayer serverPlayer : server.m_6846_().m_11314_()) {
                serverPlayer.m_213846_(component);
            }
        }
    }

    private static void teamMessage(int i, Component component, UUID uUID) {
        for (PlayerData playerData : players.values()) {
            if (playerData.team == i && !playerData.id.equals(uUID)) {
                ServerPlayer serverPlayer = player(playerData.id);
                if (serverPlayer != null) {
                    serverPlayer.m_5661_(component, true);
                }
            }
        }
    }

    private static void title(ServerPlayer serverPlayer, Component component, Component component1) {
        MatchNoticeSend.send(serverPlayer, component, component1);
    }

    public static void scanBanned(ServerPlayer serverPlayer) {
        if (!Settings.bannedItems.isEmpty() && !serverPlayer.m_7500_()) {
            Inventory inventory = serverPlayer.m_150109_();

            for (int i = 0; i < inventory.m_6643_(); i++) {
                ItemStack itemStack = inventory.m_8020_(i);
                if (!itemStack.m_41619_()) {
                    ResourceLocation resourceLocation = ForgeRegistries.ITEMS.getKey(itemStack.m_41720_());
                    if (resourceLocation != null && Settings.bannedItems.contains(resourceLocation.toString())) {
                        inventory.m_6836_(i, ItemStack.f_41583_);
                        serverPlayer.m_5661_(Component.m_237113_("Предмет запрещён на этом сервере: " + resourceLocation).m_130940_(ChatFormatting.RED), false);
                    }
                }
            }
        }
    }

    public static String statusLine() {
        return state == GameManager.State.IDLE ? "Матч не идёт" : mode.label + " — " + state.name() + ", игроков: " + players.size();
    }

    public static boolean has(UUID uUID) {
        return players.containsKey(uUID);
    }

    public static void adminTick(ServerPlayer serverPlayer) {
    }

    static final class Cap {
        String name;
        MapData.Pos pos;
        double radius;
        int color = 16768290;
        double progress;
        int owner = -1;
        boolean contested;
    }

    public static enum Mode {
        TDM("tdm", "Стенка на стенку"),
        CAPTURE("capture", "Захват точек"),
        BR("br", "Королевская битва");

        public final String id;
        public final String label;

        private Mode(String string1, String string2) {
            this.id = string1;
            this.label = string2;
        }

        public static GameManager.Mode byId(String string) {
            for (GameManager.Mode mode : values()) {
                if (mode.id.equals(string)) {
                    return mode;
                }
            }

            return null;
        }
    }

    static final class Revive {
        final UUID target;
        final long start;
        long last;

        Revive(UUID uUID, long l) {
            this.target = uUID;
            this.start = l;
            this.last = l;
        }
    }

    public static enum State {
        IDLE,
        JOINING,
        COUNTDOWN,
        RUNNING,
        ENDING;
    }
}
