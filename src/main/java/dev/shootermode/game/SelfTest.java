package dev.shootermode.game;

import com.google.gson.JsonObject;
import com.mojang.authlib.GameProfile;
import dev.shootermode.ShooterMod;
import dev.shootermode.data.KitUtil;
import dev.shootermode.data.MapData;
import dev.shootermode.data.Settings;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level.ExplosionInteraction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap.Types;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.BlockSnapshot;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.event.level.BlockEvent.EntityPlaceEvent;
import net.minecraftforge.registries.ForgeRegistries;

public final class SelfTest {
    private static final List<SelfTest.Step> steps = new ArrayList<>();
    private static int idx;
    private static int waited;
    private static boolean running;
    private static int failures;
    private static int checks;
    private static MinecraftServer server;
    private static ServerPlayer a;
    private static ServerPlayer b;
    private static ServerPlayer c;
    private static ServerPlayer d;
    private static Map<String, Double> savedSettings;
    private static MapData savedMap;
    private static double[] chestHp = new double[1];

    private SelfTest() {
    }

    private static void log(String string) {
        ShooterMod.LOGGER.info("[SELFTEST] {}", string);
        if (server != null) {
            GameManager.broadcast(Component.m_237113_("[SELFTEST] " + string));
        }
    }

    private static void check(boolean bl, String string) {
        checks++;
        if (!bl) {
            failures++;
        }

        log((bl ? "PASS  " : "FAIL  ") + string);
    }

    private static ServerPlayer bot(ServerLevel serverLevel, String string) {
        GameProfile gameProfile = new GameProfile(UUID.nameUUIDFromBytes(("selftest-" + string).getBytes()), string);
        ServerPlayer serverPlayer = new ServerPlayer(server, serverLevel, gameProfile);
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        server.m_6846_().m_11261_(connection, serverPlayer);
        return serverPlayer;
    }

    private static JsonObject choose(int i, String string) {
        JsonObject jsonObject = new JsonObject();
        jsonObject.addProperty("team", i);
        jsonObject.addProperty("class", string);
        jsonObject.addProperty("spec", false);
        return jsonObject;
    }

    private static boolean empty(ServerPlayer serverPlayer) {
        Inventory inventory = serverPlayer.m_150109_();

        for (int i = 0; i < inventory.m_6643_(); i++) {
            if (!inventory.m_8020_(i).m_41619_()) {
                return false;
            }
        }

        return true;
    }

    private static void tp(ServerPlayer serverPlayer, double d, double e, double f) {
        serverPlayer.m_8999_((ServerLevel)serverPlayer.m_9236_(), d, e, f, 0.0F, 0.0F);
    }

    public static String start(MinecraftServer minecraftServer) {
        if (running) {
            return "Самотест уже идёт";
        } else if (GameManager.active()) {
            return "Сначала остановите матч (/shooter stop)";
        } else {
            server = minecraftServer;
            steps.clear();
            idx = 0;
            waited = 0;
            failures = 0;
            checks = 0;
            running = true;
            buildSteps();
            log("=== запуск ===");
            return null;
        }
    }

    private static void buildSteps() {
        ServerLevel serverLevel = server.m_129783_();
        BlockPos blockPos = serverLevel.m_220360_();
        double dx = blockPos.m_123341_() + 0.5;
        double e = blockPos.m_123343_() + 0.5;
        double f = serverLevel.m_6924_(Types.MOTION_BLOCKING_NO_LEAVES, blockPos.m_123341_(), blockPos.m_123343_());
        BlockState[] blockStates = new BlockState[9];
        UUID[] uUIDs = new UUID[2];
        BlockState[] blockStates1 = new BlockState[2];
        steps.add(new SelfTest.Step("подготовка", () -> {
            savedSettings = new LinkedHashMap<>(Settings.values());
            savedMap = MapData.get();
            Settings.set("joinTime", 5.0);
            Settings.set("countdown", 1.0);
            Settings.set("spawnProtect", 0.0);
            Settings.set("respawnInvuln", 0.0);
            Settings.set("downedTime", 8.0);
            Settings.set("respawnDelay", 3.0);
            Settings.set("reviveTime", 1.0);
            Settings.set("reviveHealth", 6.0);
            Settings.set("tdmTickets", 0.0);
            Settings.set("respawnLimit", 1.0);
            Settings.set("testMode", 0.0);
            Settings.set("maxTeamDiff", 3.0);
            Settings.set("reviveAnyClass", 0.0);
            Settings.set("downedEnabled", 1.0);
            Settings.set("capTime", 5.0);
            Settings.set("roundTime", 10.0);
            MapData mapData = new MapData();
            mapData.spawns0.add(new MapData.Pos("minecraft:overworld", dx, f, e, 0.0F));
            mapData.spawns1.add(new MapData.Pos("minecraft:overworld", dx + 60.0, f, e, 0.0F));
            MapData.CapPoint capPoint = new MapData.CapPoint();
            capPoint.name = "A";
            capPoint.pos = new MapData.Pos("minecraft:overworld", dx, f, e, 0.0F);
            capPoint.radius = 8.0;
            mapData.points.add(capPoint);
            MapData.replace(mapData);
            a = bot(serverLevel, "bot_medic");
            b = bot(serverLevel, "bot_assault");
            c = bot(serverLevel, "bot_enemy");
            d = bot(serverLevel, "bot_assault2");
            check(server.m_6846_().m_11259_(a.m_20148_()) != null, "боты созданы и видны в списке игроков");
            Boat boat = new Boat(serverLevel, dx + 10.0, f, e + 5.0);
            serverLevel.m_7967_(boat);
            uUIDs[0] = boat.m_20148_();
            return true;
        }));
        steps.add(new SelfTest.Step("старт «Стенка на стенку»", () -> {
            String string = GameManager.start(GameManager.Mode.TDM);
            check(string == null, "матч запускается (" + string + ")");
            check(GameManager.state == GameManager.State.JOINING, "фаза выбора");
            check(GameManager.players().size() >= 3, "боты стали участниками: " + GameManager.players().size());
            return true;
        }));
        steps.add(new SelfTest.Step("выбор команд и классов", () -> {
            GameManager.onChoose(a, choose(0, "medic"));
            GameManager.onChoose(b, choose(0, "assault"));
            GameManager.onChoose(c, choose(1, "assault"));
            GameManager.onChoose(d, choose(0, "assault"));
            check(GameManager.players().get(a.m_20148_()).chose, "медик выбрал");
            GameManager.onChoose(c, choose(0, "assault"));
            check(GameManager.players().get(c.m_20148_()).team == 1, "перевод в переполненную команду отклонён (баланс)");
            return true;
        }));
        steps.add(new SelfTest.Step("ожидание отсчёта", () -> GameManager.state == GameManager.State.COUNTDOWN));
        steps.add(
            new SelfTest.Step(
                "проверка появления",
                () -> {
                    PlayerData playerData = GameManager.players().get(a.m_20148_());
                    check(
                        playerData.status == PlayerData.Status.ALIVE && GameManager.players().get(c.m_20148_()).status == PlayerData.Status.ALIVE,
                        "все возрождены"
                    );
                    check(Math.hypot(b.m_20185_() - dx, b.m_20189_() - e) < 6.0, "команда 0 появилась у своего спавна");
                    check(Math.hypot(c.m_20185_() - (dx + 60.0), c.m_20189_() - e) < 6.0, "команда 1 появилась у своего спавна");
                    check(!b.m_150109_().m_8020_(0).m_41619_(), "штурмовик получил оружие в слот 1");
                    check(
                        server.m_129896_().m_83500_(b.m_6302_()) != null && server.m_129896_().m_83500_(b.m_6302_()).m_5758_().equals("sm_t0"),
                        "игрок в scoreboard-команде sm_t0"
                    );
                    check(server.m_129896_().m_83500_(c.m_6302_()).m_5758_().equals("sm_t1"), "враг в команде sm_t1");
                    check(b.m_21023_(MobEffects.f_19597_), "на отсчёте игроки заморожены");
                    float k = c.m_21223_();
                    c.m_6469_(serverLevel.m_269111_().m_269075_(b), 5.0F);
                    check(c.m_21223_() == k, "урон на отсчёте отменяется");
                    return true;
                }
            )
        );
        steps.add(new SelfTest.Step("ожидание начала раунда", () -> GameManager.state == GameManager.State.RUNNING));
        steps.add(new SelfTest.Step("удар по союзнику и по врагу", () -> {
            tp(b, dx + 40.0, f, e);
            tp(c, dx + 42.0, f, e);
            tp(a, dx + 41.5, f, e + 1.0);
            tp(d, dx + 41.5, f, e - 1.0);
            float l = b.m_21223_();
            d.m_6469_(serverLevel.m_269111_().m_269075_(a), 5.0F);
            check(d.m_21223_() == 20.0F, "огонь по своим отменён");
            b.m_6469_(serverLevel.m_269111_().m_269075_(c), 1000.0F);
            PlayerData playerData = GameManager.players().get(b.m_20148_());
            check(playerData.status == PlayerData.Status.DOWNED, "смертельный удар -> потеря сознания (статус " + playerData.status + ")");
            check(b.m_6084_() && b.m_21223_() > 0.0F, "игрок жив, здоровье " + b.m_21223_());
            check(empty(b), "инвентарь убран (нельзя стрелять лёжа)");
            check(b.getPersistentData().m_128441_("shootermode_downed"), "инвентарь сохранён для подъёма");
            b.m_6469_(serverLevel.m_269111_().m_269075_(c), 1000.0F);
            check(GameManager.players().get(b.m_20148_()).status == PlayerData.Status.DOWNED && b.m_6084_(), "лежачего нельзя добить");
            return true;
        }));
        steps.add(new SelfTest.Step("не-медик держит ПКМ 2 с", () -> {
            tp(d, b.m_20185_() + 1.0, b.m_20186_(), b.m_20189_());
            JsonObject jsonObject = new JsonObject();
            jsonObject.addProperty("t", b.m_20148_().toString());
            GameManager.onReviveHold(d, jsonObject);
            return waited >= 40;
        }));
        steps.add(new SelfTest.Step("не-медик: подъём не идёт", () -> {
            check(GameManager.players().get(b.m_20148_()).status == PlayerData.Status.DOWNED, "штурмовик не может поднять");
            return true;
        }));
        steps.add(new SelfTest.Step("враг пытается поднять чужого", () -> {
            tp(c, b.m_20185_() + 1.0, b.m_20186_(), b.m_20189_());
            JsonObject jsonObject = new JsonObject();
            jsonObject.addProperty("t", b.m_20148_().toString());
            GameManager.onReviveHold(c, jsonObject);
            return waited >= 30;
        }));
        steps.add(new SelfTest.Step("враг: подъём не идёт", () -> {
            check(GameManager.players().get(b.m_20148_()).status == PlayerData.Status.DOWNED, "враг не может поднять чужого");
            return true;
        }));
        int[] i = new int[]{0};
        steps.add(new SelfTest.Step("медик поднимает", () -> {
            JsonObject jsonObject = new JsonObject();
            jsonObject.addProperty("t", b.m_20148_().toString());
            tp(a, b.m_20185_() + 1.5, b.m_20186_(), b.m_20189_());
            GameManager.onReviveHold(a, jsonObject);
            i[0]++;
            PlayerData playerData = GameManager.players().get(b.m_20148_());
            if (i[0] == 8) {
                check(playerData.status == PlayerData.Status.DOWNED, "через 0,4 с подъём ещё не завершён (нужна 1 с)");
            }

            return playerData.status == PlayerData.Status.ALIVE || i[0] > 60;
        }));
        steps.add(new SelfTest.Step("проверка подъёма", () -> {
            PlayerData playerData = GameManager.players().get(b.m_20148_());
            check(playerData.status == PlayerData.Status.ALIVE, "медик поднял за " + i[0] + " тиков");
            check(i[0] >= 18 && i[0] <= 24, "время подъёма близко к 1 с (" + i[0] + " тиков)");
            check(Math.abs(b.m_21223_() - 6.0F) < 0.01, "здоровье после подъёма = 6, фактически " + b.m_21223_());
            check(!b.m_150109_().m_8020_(0).m_41619_(), "инвентарь возвращён");
            check(!b.getPersistentData().m_128441_("shootermode_downed"), "временное хранилище очищено");
            check(!b.m_21023_(MobEffects.f_19597_), "эффекты лежачего сняты");
            check(GameManager.players().get(b.m_20148_()).kills == 0 && GameManager.players().get(c.m_20148_()).kills == 0, "поднятый не засчитан как убитый");
            return true;
        }));
        steps.add(new SelfTest.Step("повторное падение и истечение таймера", () -> {
            Settings.set("downedTime", 3.0);
            GameManager.players().get(c.m_20148_()).respawns = 1;
            tp(c, dx + 80.0, f, e);
            tp(b, dx + 79.0, f, e);
            c.m_6469_(serverLevel.m_269111_().m_269075_(b), 1000.0F);
            return GameManager.players().get(c.m_20148_()).status == PlayerData.Status.DOWNED || waited > 80;
        }));
        steps.add(new SelfTest.Step("ожидание смерти", () -> GameManager.players().get(c.m_20148_()).status == PlayerData.Status.OUT || waited > 200));
        steps.add(new SelfTest.Step("проверка смерти", () -> {
            PlayerData playerData = GameManager.players().get(c.m_20148_());
            check(playerData.status == PlayerData.Status.OUT, "после таймера игрок выбыл (лимит возрождений исчерпан), статус " + playerData.status);
            check(GameManager.respawnsLeft(playerData) == 0, "возрождений не осталось: " + GameManager.respawnsLeft(playerData));
            check(c.f_8941_.m_9290_() == GameType.SPECTATOR, "выбывший наблюдает");
            check(GameManager.players().get(b.m_20148_()).kills == 1, "убийство засчитано атаковавшему");
            check(GameManager.players().get(c.m_20148_()).deaths == 1, "смерть засчитана");
            return true;
        }));
        steps.add(new SelfTest.Step("ожидание конца матча", () -> GameManager.state == GameManager.State.ENDING || waited > 100));
        steps.add(new SelfTest.Step("конец матча", () -> {
            check(GameManager.state == GameManager.State.ENDING, "команда без живых игроков проиграла -> матч завершён");
            return true;
        }));
        steps.add(new SelfTest.Step("возврат игроков", () -> GameManager.state == GameManager.State.IDLE || waited > 260));
        steps.add(
            new SelfTest.Step(
                "проверка возврата",
                () -> {
                    check(GameManager.state == GameManager.State.IDLE, "после итогов матч закрылся");
                    check(
                        b.f_8941_.m_9290_() == GameType.SPECTATOR && c.f_8941_.m_9290_() == GameType.SPECTATOR && GameManager.holding(),
                        "после матча все наблюдатели до решения админа"
                    );
                    int j = GameManager.releaseHeld();
                    check(
                        j >= 2 && b.f_8941_.m_9290_() == GameType.SURVIVAL && c.f_8941_.m_9290_() == GameType.SURVIVAL,
                        "админ вернул всех в игру (" + j + "), режим игры возвращён"
                    );
                    check(empty(b) && empty(c), "кит убран, инвентарь восстановлен (был пуст)");
                    check(!b.getPersistentData().m_128441_("shootermode_prematch"), "хранилище состояния очищено");
                    check(server.m_129896_().m_83489_("sm_t0") == null, "служебные команды удалены");
                    return true;
                }
            )
        );
        steps.add(new SelfTest.Step("ожидание карты", () -> !MapRestore.restoring() || waited > 600));
        steps.add(new SelfTest.Step("старт «Захват точек»", () -> {
            tp(a, dx, f + 1.0, e);
            tp(b, dx, f + 1.0, e);
            tp(c, dx + 100.0, f + 1.0, e + 100.0);
            tp(d, dx, f + 1.0, e);
            String string = GameManager.start(GameManager.Mode.CAPTURE);
            check(string == null, "режим запускается (" + string + ")");
            GameManager.onChoose(a, choose(0, "medic"));
            GameManager.onChoose(b, choose(0, "assault"));
            GameManager.onChoose(c, choose(1, "assault"));
            GameManager.onChoose(d, choose(0, "assault"));
            return true;
        }));
        steps.add(new SelfTest.Step("ожидание раунда", () -> GameManager.state == GameManager.State.RUNNING));
        steps.add(new SelfTest.Step("захват", () -> GameManager.capOwner(0) == 0 || waited > 300));
        steps.add(new SelfTest.Step("проверка захвата и очков", () -> {
            check(GameManager.capOwner(0) == 0, "команда 0 захватила точку (прогресс " + GameManager.capProgress(0) + ")");
            return true;
        }));
        steps.add(new SelfTest.Step("ожидание очков", () -> GameManager.score(0) >= 2 || waited > 100));
        steps.add(
            new SelfTest.Step(
                "очки идут",
                () -> {
                    check(
                        GameManager.score(0) >= 2 && GameManager.score(1) == 0,
                        "очки начисляются владельцу точки: " + GameManager.score(0) + ":" + GameManager.score(1)
                    );
                    tp(c, dx + 40.0, f, e);
                    c.m_6469_(serverLevel.m_269111_().m_269075_(b), 1000.0F);
                    return true;
                }
            )
        );
        steps.add(new SelfTest.Step("ожидание", () -> waited >= 10));
        steps.add(new SelfTest.Step("смерть и возрождение в захвате", () -> {
            PlayerData playerData = GameManager.players().get(c.m_20148_());
            check(playerData.status == PlayerData.Status.DOWNED || playerData.status == PlayerData.Status.DEAD, "враг упал (" + playerData.status + ")");
            return true;
        }));
        steps.add(new SelfTest.Step("ожидание возрождения", () -> {
            PlayerData playerData = GameManager.players().get(c.m_20148_());
            return playerData.status == PlayerData.Status.ALIVE && waited > 60 || waited > 600;
        }));
        steps.add(new SelfTest.Step("проверка возрождения", () -> {
            PlayerData playerData = GameManager.players().get(c.m_20148_());
            check(playerData.status == PlayerData.Status.ALIVE, "игрок возродился по таймеру (" + playerData.status + ")");
            check(Math.hypot(c.m_20185_() - (dx + 60.0), c.m_20189_() - e) < 6.0, "возрождение у спавна своей команды");
            check(!c.m_150109_().m_8020_(0).m_41619_(), "кит выдан заново");
            return true;
        }));
        BlockPos[] blockPos1 = new BlockPos[1];
        steps.add(
            new SelfTest.Step(
                "взрыв без выпадения",
                () -> {
                    blockPos1[0] = new BlockPos((int)dx + 30, (int)f + 3, (int)e + 30);
                    blockStates1[0] = serverLevel.m_8055_(blockPos1[0]);
                    blockStates1[1] = serverLevel.m_8055_(blockPos1[0].m_7918_(50, 0, 0));

                    for (int l = -1; l <= 1; l++) {
                        for (int m = -1; m <= 1; m++) {
                            for (int n = -1; n <= 1; n++) {
                                serverLevel.m_7731_(blockPos1[0].m_7918_(l, m, n), Blocks.f_50069_.m_49966_(), 3);
                            }
                        }
                    }

                    Settings.set("explosionBreak", 1.0);
                    Settings.set("explosionNoDrops", 1.0);
                    serverLevel.m_254849_(
                        null, blockPos1[0].m_123341_() + 0.5, blockPos1[0].m_123342_() + 0.5, blockPos1[0].m_123343_() + 0.5, 4.0F, ExplosionInteraction.TNT
                    );
                    AABB aABB = new AABB(blockPos1[0]).m_82400_(8.0);
                    int o = serverLevel.m_45976_(ItemEntity.class, aABB).size();
                    check(serverLevel.m_8055_(blockPos1[0]).m_60795_(), "взрыв разрушил блок в центре");
                    check(o == 0, "после взрыва предметов на земле нет (" + o + ")");
                    return true;
                }
            )
        );
        steps.add(new SelfTest.Step("взрыв с выпадением", () -> {
            BlockPos blockPos3 = blockPos1[0].m_7918_(20, 0, 0);

            for (int j = -1; j <= 1; j++) {
                for (int k = -1; k <= 1; k++) {
                    for (int l = -1; l <= 1; l++) {
                        serverLevel.m_7731_(blockPos3.m_7918_(j, k, l), Blocks.f_50069_.m_49966_(), 3);
                    }
                }
            }

            Settings.set("explosionNoDrops", 0.0);
            serverLevel.m_254849_(null, blockPos3.m_123341_() + 0.5, blockPos3.m_123342_() + 0.5, blockPos3.m_123343_() + 0.5, 4.0F, ExplosionInteraction.TNT);
            int n = serverLevel.m_45976_(ItemEntity.class, new AABB(blockPos3).m_82400_(8.0)).size();
            check(n > 0, "при выключенной настройке предметы выпадают (" + n + ")");
            Settings.set("explosionBreak", 0.0);

            for (int o = -1; o <= 1; o++) {
                for (int p = -1; p <= 1; p++) {
                    for (int m = -1; m <= 1; m++) {
                        serverLevel.m_7731_(blockPos3.m_7918_(30 + o, p, m), Blocks.f_50069_.m_49966_(), 3);
                    }
                }
            }

            BlockPos blockPos4 = blockPos3.m_7918_(30, 0, 0);
            serverLevel.m_254849_(null, blockPos4.m_123341_() + 0.5, blockPos4.m_123342_() + 0.5, blockPos4.m_123343_() + 0.5, 4.0F, ExplosionInteraction.TNT);
            check(!serverLevel.m_8055_(blockPos4).m_60795_(), "при запрете разрушения блоки целы");
            return true;
        }));
        steps.add(new SelfTest.Step("скорость ломания", () -> {
            Settings.set("breakSpeed", 20.0);
            float h = ForgeEventFactory.getBreakSpeed(a, Blocks.f_50069_.m_49966_(), 10.0F, blockPos1[0]);
            check(Math.abs(h - 2.0F) < 0.01, "скорость ломания 20% от 10 = 2, фактически " + h);
            return true;
        }));
        steps.add(
            new SelfTest.Step(
                "запрет строительства и пульт Шахеда",
                () -> {
                    Settings.set("noPlace", 1.0);
                    BlockPos blockPos2 = new BlockPos((int)dx + 20, (int)f + 50, (int)e);
                    Block block = ForgeRegistries.BLOCKS.getValue(new ResourceLocation("skyfront:shahed_terminal"));
                    check(block != null && block != Blocks.f_50016_, "блок пульта Skyfront существует в игре");
                    if (block != null) {
                        serverLevel.m_7731_(blockPos2, block.m_49966_(), 3);
                        EntityPlaceEvent entityPlaceEvent = new EntityPlaceEvent(
                            BlockSnapshot.create(serverLevel.m_46472_(), serverLevel, blockPos2), serverLevel.m_8055_(blockPos2.m_7495_()), a
                        );
                        MinecraftForge.EVENT_BUS.post(entityPlaceEvent);
                        check(!entityPlaceEvent.isCanceled(), "пульт управления Шахеда можно ставить при запрете строительства");
                    }

                    serverLevel.m_7731_(blockPos2, Blocks.f_50069_.m_49966_(), 3);
                    EntityPlaceEvent entityPlaceEvent1 = new EntityPlaceEvent(
                        BlockSnapshot.create(serverLevel.m_46472_(), serverLevel, blockPos2), serverLevel.m_8055_(blockPos2.m_7495_()), a
                    );
                    MinecraftForge.EVENT_BUS.post(entityPlaceEvent1);
                    check(entityPlaceEvent1.isCanceled(), "обычный блок ставить нельзя");
                    check(KitCheck.droneOperatorOk(), "класс «Оператор дронов»: " + KitCheck.report());
                    return true;
                }
            )
        );
        steps.add(new SelfTest.Step("остановка", () -> {
            for (int l = 0; l < 5; l++) {
                for (int m = 0; m < 5; m++) {
                    for (int n = 0; n < 5; n++) {
                        serverLevel.m_7731_(new BlockPos((int)dx + 8 + l, (int)f + 30 + m, (int)e - 8 + n), Blocks.f_50069_.m_49966_(), 3);
                    }
                }
            }

            for (int o = 0; o < 9; o++) {
                BlockPos blockPos2 = new BlockPos((int)dx + 16 + o % 3, (int)f - 1, (int)e - 16 + o / 3);
                blockStates[o] = serverLevel.m_8055_(blockPos2);
                serverLevel.m_7731_(blockPos2, Blocks.f_50016_.m_49966_(), 3);
            }

            Entity entity = serverLevel.m_8791_(uUIDs[0]);
            check(entity != null, "лодка, стоявшая до матча, на месте");
            if (entity != null) {
                entity.m_6034_(dx + 50.0, f + 3.0, e);
            }

            Boat boat = new Boat(serverLevel, dx + 12.0, f, e + 5.0);
            serverLevel.m_7967_(boat);
            uUIDs[1] = boat.m_20148_();
            GameManager.stop();
            check(GameManager.state == GameManager.State.IDLE, "админская остановка возвращает всё в исходное");
            return true;
        }));
        steps.add(new SelfTest.Step("ожидание восстановления карты", () -> !MapRestore.restoring() || waited > 600));
        steps.add(
            new SelfTest.Step(
                "проверка восстановления карты",
                () -> {
                    check(!MapRestore.restoring(), "восстановление карты завершилось");
                    check(serverLevel.m_8055_(blockPos1[0]) == blockStates1[0], "блок, разрушенный взрывом, восстановлен: " + serverLevel.m_8055_(blockPos1[0]));
                    check(
                        serverLevel.m_8055_(blockPos1[0].m_7918_(50, 0, 0)) == blockStates1[1],
                        "блок, поставленный за матч, убран: " + serverLevel.m_8055_(blockPos1[0].m_7918_(50, 0, 0))
                    );
                    check(serverLevel.m_8055_(new BlockPos((int)dx + 10, (int)f + 32, (int)e - 6)).m_60795_(), "каменная башня в небе убрана");
                    boolean bl = true;

                    for (int l = 0; l < 9; l++) {
                        bl &= serverLevel.m_8055_(new BlockPos((int)dx + 16 + l % 3, (int)f - 1, (int)e - 16 + l / 3)) == blockStates[l];
                    }

                    check(bl, "яма в земле заделана тем же блоком");
                    check(MapRestore.lastRestoredBlocks() >= 125, "восстановлено блоков: " + MapRestore.lastRestoredBlocks());
                    Entity entity = serverLevel.m_8791_(uUIDs[0]);
                    check(entity != null && Math.abs(entity.m_20185_() - (dx + 10.0)) < 2.0, "техника возвращена на исходное место");
                    check(serverLevel.m_8791_(uUIDs[1]) == null, "лишняя техника, появившаяся за матч, удалена");
                    if (entity != null) {
                        entity.m_146870_();
                    }

                    return true;
                }
            )
        );
        double[] g = new double[1];
        steps.add(new SelfTest.Step("ожидание карты", () -> !MapRestore.restoring() || waited > 600));
        steps.add(new SelfTest.Step("старт «Королевской битвы»", () -> {
            g[0] = serverLevel.m_6857_().m_61959_();
            MapData mapData = MapData.get();
            mapData.brCenter = new MapData.Pos("minecraft:overworld", dx + 300.0, f, e + 300.0, 0.0F);
            Settings.set("brRadius", 40.0);
            Settings.set("brBorder", 1.0);
            Settings.set("brBorderDelay", 1.0);
            Settings.set("brBorderTime", 20.0);
            Settings.set("brBorderEnd", 10.0);
            Settings.set("brDowned", 0.0);
            String string = GameManager.start(GameManager.Mode.BR);
            check(string == null, "битва запускается (" + string + ")");

            for (ServerPlayer serverPlayer : new ServerPlayer[]{a, b, c, d}) {
                GameManager.onChoose(serverPlayer, choose(-1, "assault"));
            }

            return true;
        }));
        steps.add(new SelfTest.Step("ожидание раунда битвы", () -> GameManager.state == GameManager.State.RUNNING));
        steps.add(new SelfTest.Step("проверка случайного спавна", () -> {
            boolean bl = true;
            boolean bl1 = false;

            for (ServerPlayer serverPlayer : new ServerPlayer[]{a, b, c, d}) {
                if (Math.hypot(serverPlayer.m_20185_() - (dx + 300.0), serverPlayer.m_20189_() - (e + 300.0)) > 41.0) {
                    bl = false;
                }

                if (Math.abs(serverPlayer.m_20185_() - a.m_20185_()) > 1.0) {
                    bl1 = true;
                }
            }

            check(bl, "все появились в радиусе 40 вокруг центра битвы");
            check(bl1, "точки появления разные");
            check(Math.abs(serverLevel.m_6857_().m_61959_() - 80.0) < 0.5, "зона = 80 блоков (радиус 40), фактически " + serverLevel.m_6857_().m_61959_());
            check(server.m_129896_().m_83500_(a.m_6302_()).m_5758_().equals("sm_ffa"), "в битве все в общей команде без имён");
            return true;
        }));
        steps.add(new SelfTest.Step("ожидание сужения", () -> waited >= 80));
        steps.add(new SelfTest.Step("проверка сужения и смерти", () -> {
            check(serverLevel.m_6857_().m_61959_() < 79.0, "зона сужается: " + serverLevel.m_6857_().m_61959_());
            b.m_6469_(serverLevel.m_269111_().m_269075_(a), 1000.0F);
            check(GameManager.players().get(b.m_20148_()).status == PlayerData.Status.OUT, "без потери сознания: смертельный удар сразу выводит из битвы");
            check(GameManager.players().get(a.m_20148_()).kills == 1, "убийство засчитано");
            return true;
        }));
        steps.add(new SelfTest.Step("убиваем остальных", () -> {
            c.m_6469_(serverLevel.m_269111_().m_269075_(a), 1000.0F);
            d.m_6469_(serverLevel.m_269111_().m_269075_(a), 1000.0F);
            return true;
        }));
        steps.add(new SelfTest.Step("победитель битвы", () -> GameManager.state == GameManager.State.ENDING || waited > 100));
        steps.add(new SelfTest.Step("проверка победителя", () -> {
            check(GameManager.state == GameManager.State.ENDING, "остался один — битва завершена");
            return true;
        }));
        steps.add(new SelfTest.Step("ожидание возврата", () -> GameManager.state == GameManager.State.IDLE || waited > 260));
        steps.add(new SelfTest.Step("проверка границы мира и запрета предметов", () -> {
            check(a.f_8941_.m_9290_() == GameType.SPECTATOR, "после битвы игроки тоже наблюдатели");
            check(Math.abs(serverLevel.m_6857_().m_61959_() - g[0]) < 0.5, "граница мира возвращена: " + serverLevel.m_6857_().m_61959_());
            ItemStack itemStack = KitUtil.make("ashvehicle:nuclearbombitem", 1);
            check(!itemStack.m_41619_(), "предмет ядерной бомбы существует в игре");
            a.m_150109_().m_6836_(5, itemStack);
            GameManager.scanBanned(a);
            check(a.m_150109_().m_8020_(5).m_41619_(), "ядерная бомба удалена из инвентаря");
            return true;
        }));
        steps.add(new SelfTest.Step("уборка", () -> {
            GameManager.releaseHeld();
            server.m_6846_().m_11286_(a);
            server.m_6846_().m_11286_(b);
            server.m_6846_().m_11286_(c);
            server.m_6846_().m_11286_(d);
            Settings.values().clear();
            Settings.values().putAll(savedSettings);
            MapData.replace(savedMap);
            log("=== итог: проверок " + checks + ", провалено " + failures + " ===");
            return true;
        }));
    }

    public static void tick() {
        if (running && server != null) {
            if (idx >= steps.size()) {
                running = false;
            } else {
                SelfTest.Step step = steps.get(idx);

                boolean bl;
                try {
                    bl = step.action().getAsBoolean();
                } catch (Throwable throwable) {
                    ShooterMod.LOGGER.error("[SELFTEST] исключение на шаге " + step.name(), throwable);
                    check(false, "исключение на шаге «" + step.name() + "»: " + throwable);
                    failTear();
                    return;
                }

                waited++;
                if (bl) {
                    idx++;
                    waited = 0;
                } else if (waited > 900) {
                    check(false, "таймаут шага «" + step.name() + "»");
                    failTear();
                }
            }
        }
    }

    private static void failTear() {
        running = false;

        try {
            GameManager.stop();
        } catch (Throwable throwable1) {
        }

        for (ServerPlayer serverPlayer : new ServerPlayer[]{a, b, c, d}) {
            try {
                if (serverPlayer != null) {
                    server.m_6846_().m_11286_(serverPlayer);
                }
            } catch (Throwable throwable) {
            }
        }

        if (savedSettings != null) {
            Settings.values().clear();
            Settings.values().putAll(savedSettings);
        }

        if (savedMap != null) {
            MapData.replace(savedMap);
        }

        log("=== прервано: проверок " + checks + ", провалено " + failures + " ===");
    }

    private record Step(String name, BooleanSupplier action) {
    }
}
