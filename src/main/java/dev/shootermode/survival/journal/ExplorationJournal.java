package dev.shootermode.survival.journal;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.shootermode.game.GameManager;
import dev.shootermode.net.Net;
import dev.shootermode.survival.RecoveryMarks;
import dev.shootermode.survival.SurvivalEvents;
import dev.shootermode.survival.SurvivalLaunch;
import dev.shootermode.survival.VehicleProfiles;
import dev.shootermode.survival.device.SurvivalDevices;
import dev.shootermode.survival.npc.CampRecovery;
import dev.shootermode.survival.npc.SurvivorErrands;
import dev.shootermode.survival.npc.SurvivorNpc;
import java.nio.charset.StandardCharsets;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.Team;
import net.minecraftforge.event.TickEvent.Phase;
import net.minecraftforge.event.TickEvent.PlayerTickEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent.EntityInteract;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber.Bus;
import net.minecraftforge.registries.ForgeRegistries;

@EventBusSubscriber(modid = "shootermode", bus = Bus.FORGE)
public final class ExplorationJournal extends SavedData {
    private static final int NPC_RANGE = 24;
    private static final int EACH_SCAN = 40;
    private static final int MAX_SIGHT_TESTS = 12;
    private static final int REFRESH_NPC_TICKS = 60;
    private static final int MAX_ALLY_MARKS = 32;
    private static final int MAX_ALLIES = 8;
    private static final WeakHashMap<ServerPlayer, ExplorationJournal.RequestTimes> REQUESTS = new WeakHashMap<>();
    private static final WeakHashMap<ServerPlayer, UUID> RIDES = new WeakHashMap<>();
    private final JournalBook book = new JournalBook();
    private final InterceptArchive comms = new InterceptArchive();
    private long refreshedNpcsAt = -1L;

    private static ExplorationJournal of(ServerPlayer serverPlayer) {
        return serverPlayer.m_284548_()
            .m_7654_()
            .m_129783_()
            .m_8895_()
            .m_164861_(ExplorationJournal::read, ExplorationJournal::new, "shootermode_survival_journal_" + serverPlayer.m_20148_());
    }

    static boolean eligible(ServerPlayer serverPlayer) {
        return serverPlayer.m_6084_()
            && !serverPlayer.m_5833_()
            && !serverPlayer.m_7500_()
            && serverPlayer.m_284548_() == serverPlayer.m_284548_().m_7654_().m_129783_()
            && !GameManager.active()
            && SurvivalEvents.enabled(serverPlayer.m_284548_().m_7654_())
            && !SurvivalLaunch.pending(serverPlayer);
    }

    static boolean heldPda(ServerPlayer serverPlayer) {
        return SurvivalDevices.isAtlas(serverPlayer.m_21205_()) || SurvivalDevices.isAtlas(serverPlayer.m_21206_());
    }

    public static void receive(ServerPlayer serverPlayer, JsonObject jsonObject) {
        if (!PdaChatServer.receive(serverPlayer, jsonObject)) {
            String string = string(jsonObject, "a");
            boolean bl = string.equals("open");
            if (bl || string.equals("mark") || string.equals("remove") || string.equals("rename")) {
                long l = serverPlayer.m_284548_().m_46467_();
                ExplorationJournal.RequestTimes requestTimes = REQUESTS.getOrDefault(serverPlayer, new ExplorationJournal.RequestTimes(-100L, -100L));
                long m = bl ? requestTimes.open() : requestTimes.mutation();
                if (l < m || l - m >= (bl ? 10 : 5)) {
                    REQUESTS.put(
                        serverPlayer,
                        bl ? new ExplorationJournal.RequestTimes(l, requestTimes.mutation()) : new ExplorationJournal.RequestTimes(requestTimes.open(), l)
                    );
                    if (eligible(serverPlayer) && heldPda(serverPlayer)) {
                        ExplorationJournal explorationJournal = of(serverPlayer);
                        String string1 = "";
                        if (string.equals("mark")) {
                            BlockPos blockPos = markerPosition(serverPlayer, jsonObject);
                            if (blockPos == null) {
                                string1 = "Выбери загруженную точку в пределах 256 блоков.";
                            } else if (!explorationJournal.book.mark(string(jsonObject, "name"), blockPos.m_123341_(), blockPos.m_123343_())) {
                                string1 = "Введите название или удалите одну из меток.";
                            } else {
                                explorationJournal.m_77762_();
                            }
                        } else if (string.equals("remove")) {
                            UUID uUID = entryId(string(jsonObject, "id"));
                            if (explorationJournal.book.removeMarker(uUID)) {
                                explorationJournal.m_77762_();
                            } else {
                                string1 = "Можно убрать только свою метку.";
                            }
                        } else if (string.equals("rename")) {
                            UUID uUID1 = entryId(string(jsonObject, "id"));
                            if (explorationJournal.book.renameMarker(uUID1, string(jsonObject, "name"))) {
                                explorationJournal.m_77762_();
                            } else {
                                string1 = "Укажи название своей метки.";
                            }
                        }

                        explorationJournal.refreshKnownNpcs(serverPlayer, l);
                        reply(serverPlayer, explorationJournal.book, string1);
                    } else {
                        reply(serverPlayer, null, "Журнал доступен в Выживании, пока КПК в руке.");
                    }
                }
            }
        }
    }

    private static BlockPos markerPosition(ServerPlayer serverPlayer, JsonObject jsonObject) {
        BlockPos blockPos = serverPlayer.m_20183_();
        if (!jsonObject.has("x") && !jsonObject.has("z")) {
            return blockPos;
        } else {
            Integer integer = integer(jsonObject, "x");
            Integer integer1 = integer(jsonObject, "z");
            if (integer != null && integer1 != null && JournalBook.near(blockPos.m_123341_(), blockPos.m_123343_(), integer, integer1)) {
                BlockPos blockPos1 = new BlockPos(integer, blockPos.m_123342_(), integer1);
                ServerLevel serverLevel = serverPlayer.m_284548_();
                return serverLevel.m_6857_().m_61937_(blockPos1) && serverLevel.m_7726_().m_7131_(integer >> 4, integer1 >> 4) != null ? blockPos1 : null;
            } else {
                return null;
            }
        }
    }

    private static Integer integer(JsonObject jsonObject, String string) {
        JsonElement jsonElement = jsonObject.get(string);
        if (jsonElement != null && jsonElement.isJsonPrimitive() && jsonElement.getAsJsonPrimitive().isNumber() && jsonElement.getAsString().length() <= 11) {
            try {
                return jsonElement.getAsBigDecimal().intValueExact();
            } catch (NumberFormatException | ArithmeticException arithmeticException) {
                return null;
            }
        } else {
            return null;
        }
    }

    private static UUID entryId(String string) {
        if (string.length() != 36) {
            return null;
        } else {
            try {
                return UUID.fromString(string);
            } catch (IllegalArgumentException illegalArgumentException) {
                return null;
            }
        }
    }

    private static String string(JsonObject jsonObject, String string) {
        if (jsonObject == null) {
            return "";
        } else {
            JsonElement jsonElement = jsonObject.get(string);
            return jsonElement != null && jsonElement.isJsonPrimitive() && jsonElement.getAsJsonPrimitive().isString() ? jsonElement.getAsString() : "";
        }
    }

    private static void reply(ServerPlayer serverPlayer, JournalBook journalBook, String string) {
        JsonObject jsonObject = new JsonObject();
        jsonObject.addProperty("ok", string.isEmpty());
        jsonObject.addProperty("error", string);
        long l = journalBook == null ? 0L : SurvivalEvents.activeWaveSerial(serverPlayer.m_284548_());
        JsonArray jsonArray = journalRows(journalBook, l);
        if (journalBook != null) {
            appendAllyMarks(serverPlayer, jsonArray);
            RecoveryMarks.append(serverPlayer, jsonArray);
            jsonObject.add("comms", of(serverPlayer).comms.response());
            String string1 = SurvivorErrands.activeTask(serverPlayer);
            String string2 = CampRecovery.activeTask(serverPlayer);
            if (string2 != null) {
                string1 = string1 == null ? string2 : string2 + "\n" + string1;
            }

            if (string1 != null) {
                jsonObject.addProperty("task", string1);
            }
        }

        jsonObject.add("entries", jsonArray);
        Net.toPlayer(serverPlayer, "journal", jsonObject.toString());
    }

    static JsonArray journalRows(JournalBook journalBook) {
        return journalRows(journalBook, 0L);
    }

    static JsonArray journalRows(JournalBook journalBook, long l) {
        UUID uUID = l <= 0L ? null : waveId(l);
        JsonArray jsonArray = new JsonArray();
        if (journalBook == null) {
            return jsonArray;
        } else {
            List list = journalBook.visibleEntries();

            for (int i = list.size() - 1; i >= 0; i--) {
                JournalBook.Entry entry = (JournalBook.Entry)list.get(i);
                if (entry.kind() != JournalBook.Kind.RADIO || !entry.body().isBlank()) {
                    int j = switch (entry.kind()) {
                        case RADIO -> entry.radius();
                        case ACTIVITY, WAVE -> 32;
                        default -> 0;
                    };

                    String string = switch (entry.kind()) {
                        case RADIO -> entry.body()
                            + (
                                entry.radius() == 0
                                    ? " Точное место отмечено на карте."
                                    : " На карте показана область поиска (радиус " + entry.radius() + " блоков)."
                            );
                        case ACTIVITY, WAVE -> {
                            if (entry.kind() == JournalBook.Kind.WAVE && Objects.equals(entry.subject(), uUID) && uUID != null) {
                                yield "Волна ещё идёт. Если снаряжения мало, лучше покинуть район.";
                            }

                            yield "Здесь ранее отмечали волну. Это архивная отметка, не текущая опасная зона.";
                        }
                        case MARKER -> "Личная метка. Только ты можешь её менять.";
                        case NPC -> "Последняя отметка знакомого. Обновляется до 500 блоков, только у загруженных персонажей.";
                        case VEHICLE -> "Место использования или наблюдения. Не живая позиция машины.";
                    };
                    String string1 = entry.kind() != JournalBook.Kind.WAVE || uUID != null && uUID.equals(entry.subject()) ? entry.label() : "Волна прошла";
                    jsonArray.add(wireRow(entry.id(), entry.kind().wire(), string1, entry.x(), entry.z(), j, string));
                }
            }

            return jsonArray;
        }
    }

    private static JsonObject wireRow(UUID uUID, String string, String string1, int i, int j, int k, String string2) {
        JsonObject jsonObject = new JsonObject();
        jsonObject.addProperty("id", uUID.toString());
        jsonObject.addProperty("kind", string);
        jsonObject.addProperty("label", string1);
        jsonObject.addProperty("x", i);
        jsonObject.addProperty("z", j);
        jsonObject.addProperty("exact", k == 0);
        jsonObject.addProperty("radius", k);
        jsonObject.addProperty("dim", "minecraft:overworld");
        jsonObject.addProperty("body", string2);
        return jsonObject;
    }

    private static void appendAllyMarks(ServerPlayer serverPlayer, JsonArray jsonArray) {
        Team team = serverPlayer.m_5647_();
        if (team != null && !team.m_5758_().equals("sm_t0") && !team.m_5758_().equals("sm_t1") && !team.m_5758_().equals("sm_ffa")) {
            int i = 0;
            int j = 0;

            for (ServerPlayer serverPlayer1 : serverPlayer.m_284548_().m_6907_()) {
                if (serverPlayer1 != serverPlayer && serverPlayer1.m_5647_() == team && eligible(serverPlayer1)) {
                    if (++i > 8) {
                        break;
                    }

                    List list = of(serverPlayer1).book.visibleEntries();

                    for (int k = list.size() - 1; k >= 0; k--) {
                        JournalBook.AllyMarker allyMarker = JournalBook.allyMarker(
                            serverPlayer.m_20148_(), serverPlayer1.m_20148_(), (JournalBook.Entry)list.get(k)
                        );
                        if (allyMarker != null) {
                            jsonArray.add(
                                wireRow(
                                    allyMarker.id(),
                                    "ally_marker",
                                    allyMarker.label(),
                                    allyMarker.x(),
                                    allyMarker.z(),
                                    0,
                                    "Личная метка союзника. Только чтение."
                                )
                            );
                            if (++j >= 32) {
                                return;
                            }
                        }
                    }
                }
            }
        }
    }

    private void refreshKnownNpcs(ServerPlayer serverPlayer, long l) {
        if (this.refreshedNpcsAt < 0L || l < this.refreshedNpcsAt || l - this.refreshedNpcsAt >= 60L) {
            this.refreshedNpcsAt = l;
            ServerLevel serverLevel = serverPlayer.m_284548_();

            for (JournalBook.Entry entry : this.book.visibleEntries()) {
                if (entry.kind() == JournalBook.Kind.NPC
                    && serverLevel.m_8791_(entry.subject()) instanceof SurvivorNpc survivorNpc
                    && survivorNpc.m_6084_()
                    && !survivorNpc.m_213877_()
                    && survivorNpc.m_9236_() == serverLevel
                    && !survivorNpc.m_20177_(serverPlayer)) {
                    BlockPos blockPos = survivorNpc.m_20183_();
                    double d = serverPlayer.m_20280_(survivorNpc);
                    if (!(d > 250000.0) && serverLevel.m_6857_().m_61937_(blockPos)) {
                        boolean bl = serverLevel.m_7726_().m_7131_(blockPos.m_123341_() >> 4, blockPos.m_123343_() >> 4) != null;
                        if (JournalBook.trackable(d, true, bl, true)
                            && this.book.refresh(JournalBook.Kind.NPC, entry.subject(), blockPos.m_123341_(), blockPos.m_123343_())) {
                            this.m_77762_();
                        }
                    }
                }
            }
        }
    }

    private void record(JournalBook.Kind kind, UUID uUID, String string, BlockPos blockPos) {
        if (this.book.discover(kind, uUID, string, blockPos.m_123341_(), blockPos.m_123343_())) {
            this.m_77762_();
        }
    }

    @Deprecated
    public static void radioHeard(ServerPlayer serverPlayer, UUID uUID, int i) {
    }

    public static ExplorationJournal.SearchArea cacheSearchArea(BlockPos blockPos) {
        return cacheSearchArea(blockPos, 46);
    }

    public static ExplorationJournal.SearchArea cacheSearchArea(BlockPos blockPos, int i) {
        return blockPos != null && JournalBook.valid(blockPos.m_123341_(), blockPos.m_123343_()) && JournalBook.validRadioRadius(i)
            ? new ExplorationJournal.SearchArea(JournalBook.searchCenter(blockPos.m_123341_(), i), JournalBook.searchCenter(blockPos.m_123343_(), i), i)
            : null;
    }

    public static boolean hasRadioLead(ServerPlayer serverPlayer, UUID uUID) {
        return serverPlayer != null
            && uUID != null
            && serverPlayer.m_284548_() == serverPlayer.m_284548_().m_7654_().m_129783_()
            && of(serverPlayer).book.hasRadioLead(uUID);
    }

    public static boolean radioHeard(ServerPlayer serverPlayer, UUID uUID, int i, String string, ExplorationJournal.SearchArea searchArea) {
        if (eligible(serverPlayer)
            && uUID != null
            && i >= 1
            && i <= 4
            && searchArea != null
            && JournalBook.validRadioArea(searchArea.x(), searchArea.z(), searchArea.radius())) {
            Item item = SurvivalDevices.RADIO.get();
            if (!serverPlayer.m_21205_().m_150930_(item) && !serverPlayer.m_21206_().m_150930_(item)) {
                return false;
            } else {
                ExplorationJournal explorationJournal = of(serverPlayer);
                if (!explorationJournal.book.decodeRadio(uUID, "Радиосигнал: канал " + i, string, searchArea.x(), searchArea.z(), searchArea.radius())) {
                    return false;
                } else {
                    explorationJournal.m_77762_();
                    return true;
                }
            }
        } else {
            return false;
        }
    }

    public static boolean recordIntercept(ServerPlayer serverPlayer, UUID uUID, String string, String string1, String string2, int i, int j) {
        if (!eligible(serverPlayer)) {
            return false;
        } else {
            Item item = SurvivalDevices.RADIO.get();
            if (!serverPlayer.m_21205_().m_150930_(item) && !serverPlayer.m_21206_().m_150930_(item)) {
                return false;
            } else {
                ExplorationJournal explorationJournal = of(serverPlayer);
                if (!explorationJournal.comms
                    .record(new InterceptArchive.Entry(uUID, string, string1, string2, i, j, Math.max(0L, serverPlayer.m_284548_().m_46468_())))) {
                    return false;
                } else {
                    explorationJournal.m_77762_();
                    return true;
                }
            }
        }
    }

    public static boolean radioDepleted(ServerPlayer serverPlayer, UUID uUID) {
        if (!eligible(serverPlayer)) {
            return false;
        } else {
            ExplorationJournal explorationJournal = of(serverPlayer);
            if (!explorationJournal.book.retireRadio(uUID)) {
                return false;
            } else {
                explorationJournal.cacheIntelChanged(serverPlayer);
                return true;
            }
        }
    }

    public static void reconcileDepletedRadio(ServerPlayer serverPlayer, Predicate<UUID> predicate) {
        if (eligible(serverPlayer) && predicate != null) {
            ExplorationJournal explorationJournal = of(serverPlayer);
            if (explorationJournal.reconcileRadio(predicate)) {
                explorationJournal.cacheIntelChanged(serverPlayer);
            }
        }
    }

    boolean reconcileRadio(Predicate<UUID> predicate) {
        boolean bl = false;

        for (JournalBook.Entry entry : this.book.entries()) {
            if (entry.kind() == JournalBook.Kind.RADIO && predicate.test(entry.subject())) {
                bl |= this.book.retireRadio(entry.subject());
            }
        }

        return bl;
    }

    private void cacheIntelChanged(ServerPlayer serverPlayer) {
        this.m_77762_();
        if (heldPda(serverPlayer)) {
            reply(serverPlayer, this.book, "");
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void contacted(EntityInteract entityInteract) {
        if (entityInteract.getEntity() instanceof ServerPlayer serverPlayer && eligible(serverPlayer)) {
            Entity entity = entityInteract.getTarget();
            if (entity.m_6084_() && !entity.m_20177_(serverPlayer) && !(serverPlayer.m_20280_(entity) > 36.0) && visible(serverPlayer, entity)) {
                if (entity instanceof SurvivorNpc survivorNpc) {
                    rememberNpc(of(serverPlayer), survivorNpc);
                } else if (entity.m_20197_().isEmpty() && namedVehicle(entity)) {
                    rememberVehicle(of(serverPlayer), entity, "Осмотрен");
                }
            }
        }
    }

    public static void waveAnnouncedNearby(ServerPlayer serverPlayer, long l, BlockPos blockPos) {
        if (l > 0L && blockPos != null && eligible(serverPlayer) && !(blockPos.m_203193_(serverPlayer.m_20182_()) > 1600.0)) {
            ServerLevel serverLevel = serverPlayer.m_284548_();
            if (serverLevel.m_6857_().m_61937_(blockPos) && serverLevel.m_7726_().m_7131_(blockPos.m_123341_() >> 4, blockPos.m_123343_() >> 4) != null) {
                UUID uUID = waveId(l);
                of(serverPlayer).record(JournalBook.Kind.WAVE, uUID, "Волна заражённых", blockPos);
            }
        }
    }

    static UUID waveId(long l) {
        return UUID.nameUUIDFromBytes(("witnessed-wave:" + l).getBytes(StandardCharsets.UTF_8));
    }

    @SubscribeEvent
    public static void tick(PlayerTickEvent playerTickEvent) {
        if (playerTickEvent.phase == Phase.END && playerTickEvent.player instanceof ServerPlayer serverPlayer) {
            long l = serverPlayer.m_284548_().m_46467_();
            boolean bl = (l + serverPlayer.m_19879_()) % 40L == 0L;
            if (bl || serverPlayer.m_20159_() || RIDES.containsKey(serverPlayer)) {
                if (!eligible(serverPlayer)) {
                    RIDES.remove(serverPlayer);
                } else {
                    Entity entity = serverPlayer.m_20201_();
                    if (entity != serverPlayer && entity.m_6084_() && vehicleType(entity) != null) {
                        if (!entity.m_20148_().equals(RIDES.get(serverPlayer))) {
                            RIDES.put(serverPlayer, entity.m_20148_());
                            rememberVehicle(of(serverPlayer), entity, "Использован");
                        }
                    } else {
                        RIDES.remove(serverPlayer);
                    }

                    if (bl) {
                        var list = serverPlayer.m_284548_()
                            .m_6443_(
                                SurvivorNpc.class,
                                serverPlayer.m_20191_().m_82400_(24.0),
                                survivorNpc1 -> survivorNpc1.m_6084_() && !survivorNpc1.m_20177_(serverPlayer) && serverPlayer.m_20280_(survivorNpc1) <= 576.0
                            )
                            .stream()
                            .sorted(Comparator.comparingDouble(serverPlayer::m_20280_))
                            .limit(12L)
                            .toList();
                        ExplorationJournal explorationJournal = null;

                        for (SurvivorNpc survivorNpc : list) {
                            if (inView(serverPlayer, survivorNpc) && visible(serverPlayer, survivorNpc)) {
                                if (explorationJournal == null) {
                                    explorationJournal = of(serverPlayer);
                                }

                                boolean bl1 = explorationJournal.book.knows(JournalBook.Kind.NPC, survivorNpc.m_20148_());
                                rememberNpc(explorationJournal, survivorNpc);
                                Entity entity1 = survivorNpc.m_20201_();
                                if (bl1
                                    && entity1 != survivorNpc
                                    && entity1.m_6084_()
                                    && !entity1.m_20177_(serverPlayer)
                                    && serverPlayer.m_20280_(entity1) <= 576.0
                                    && inView(serverPlayer, entity1)
                                    && visible(serverPlayer, entity1)) {
                                    rememberVehicle(explorationJournal, entity1, "Замечен у выжившего");
                                }
                            }
                        }

                        for (Entity entity2 : serverPlayer.m_284548_()
                            .m_6249_(
                                serverPlayer,
                                serverPlayer.m_20191_().m_82400_(24.0),
                                entity3 -> entity3.m_6084_()
                                    && !entity3.m_20177_(serverPlayer)
                                    && entity3.m_20197_().isEmpty()
                                    && serverPlayer.m_20280_(entity3) <= 576.0
                                    && namedVehicle(entity3)
                            )
                            .stream()
                            .sorted(Comparator.comparingDouble(serverPlayer::m_20280_))
                            .limit(8L)
                            .toList()) {
                            if (inView(serverPlayer, entity2) && visible(serverPlayer, entity2)) {
                                if (explorationJournal == null) {
                                    explorationJournal = of(serverPlayer);
                                }

                                rememberVehicle(explorationJournal, entity2, "Замечен");
                            }
                        }
                    }
                }
            }
        }
    }

    private static boolean inView(ServerPlayer serverPlayer, Entity entity) {
        Vec3 vec3 = entity.m_146892_().m_82546_(serverPlayer.m_146892_());
        return vec3.m_82556_() < 0.25 || serverPlayer.m_20154_().m_82526_(vec3.m_82541_()) >= 0.25;
    }

    private static boolean visible(ServerPlayer serverPlayer, Entity entity) {
        BlockPos blockPos = serverPlayer.m_20183_();
        BlockPos blockPos1 = entity.m_20183_();
        ServerChunkCache serverChunkCache = serverPlayer.m_284548_().m_7726_();

        for (int i = Math.min(blockPos.m_123341_(), blockPos1.m_123341_()) - 1 >> 4; i <= Math.max(blockPos.m_123341_(), blockPos1.m_123341_()) + 1 >> 4; i++) {
            for (int j = Math.min(blockPos.m_123343_(), blockPos1.m_123343_()) - 1 >> 4;
                j <= Math.max(blockPos.m_123343_(), blockPos1.m_123343_()) + 1 >> 4;
                j++
            ) {
                if (serverChunkCache.m_7131_(i, j) == null) {
                    return false;
                }
            }
        }

        return serverPlayer.m_142582_(entity);
    }

    private static void rememberNpc(ExplorationJournal explorationJournal, SurvivorNpc survivorNpc) {
        explorationJournal.record(JournalBook.Kind.NPC, survivorNpc.m_20148_(), survivorNpc.m_5446_().getString(), survivorNpc.m_20183_());
    }

    private static void rememberVehicle(ExplorationJournal explorationJournal, Entity entity, String string) {
        String string1 = vehicleType(entity);
        if (string1 != null) {
            BlockPos blockPos = entity.m_20183_();
            if (explorationJournal.book.refresh(JournalBook.Kind.VEHICLE, entity.m_20148_(), blockPos.m_123341_(), blockPos.m_123343_())) {
                explorationJournal.m_77762_();
            } else {
                explorationJournal.record(JournalBook.Kind.VEHICLE, entity.m_20148_(), string + ": " + string1, blockPos);
            }
        }
    }

    private static boolean namedVehicle(Entity entity) {
        if (!(entity instanceof Boat) && !(entity instanceof AbstractMinecart)) {
            ResourceLocation resourceLocation = ForgeRegistries.ENTITY_TYPES.getKey(entity.m_6095_());
            return resourceLocation == null ? false : VehicleProfiles.label(resourceLocation) != null;
        } else {
            return true;
        }
    }

    private static String vehicleType(Entity entity) {
        if (entity instanceof Boat) {
            return "лодка";
        } else if (entity instanceof AbstractMinecart) {
            return "вагонетка";
        } else {
            ResourceLocation resourceLocation = ForgeRegistries.ENTITY_TYPES.getKey(entity.m_6095_());
            if (resourceLocation == null) {
                return null;
            } else {
                String string = VehicleProfiles.label(resourceLocation);
                if (string != null) {
                    return string;
                } else {
                    return !resourceLocation.m_135827_().equals("superbwarfare") && !resourceLocation.m_135827_().equals("vvp") ? null : "транспорт";
                }
            }
        }
    }

    private static ExplorationJournal read(CompoundTag compoundTag) {
        ExplorationJournal explorationJournal = new ExplorationJournal();
        int i = compoundTag.m_128451_("version");
        if (i >= 1 && i <= 4) {
            explorationJournal.comms.restore(compoundTag.m_128437_("intercepts", 10));
            if (i >= 3) {
                ListTag listTag = compoundTag.m_128437_(i == 3 ? "archivedRadio" : "retiredRadio", 11);

                for (int j = 0; j < Math.min(8192, listTag.size()); j++) {
                    try {
                        explorationJournal.book.restoreRetiredRadio(NbtUtils.m_129233_(listTag.get(j)));
                    } catch (IllegalArgumentException illegalArgumentException1) {
                    }
                }

                if (i == 3 && !listTag.isEmpty()) {
                    explorationJournal.m_77762_();
                }
            }

            ListTag listTag1 = compoundTag.m_128437_("entries", 10);

            for (int k = 0; k < Math.min(4200, listTag1.size()); k++) {
                CompoundTag compoundTag1 = listTag1.m_128728_(k);
                if (compoundTag1.m_128403_("id") && compoundTag1.m_128425_("x", 3) && compoundTag1.m_128425_("z", 3)) {
                    try {
                        JournalBook.Kind kind = JournalBook.Kind.valueOf(compoundTag1.m_128461_("kind"));
                        if (kind != JournalBook.Kind.ACTIVITY && (kind != JournalBook.Kind.WAVE || i >= 3)) {
                            UUID uUID = compoundTag1.m_128403_("subject") ? compoundTag1.m_128342_("subject") : null;
                            JournalBook.Entry entry = new JournalBook.Entry(
                                compoundTag1.m_128342_("id"),
                                kind,
                                uUID,
                                compoundTag1.m_128461_("label"),
                                compoundTag1.m_128451_("x"),
                                compoundTag1.m_128451_("z"),
                                compoundTag1.m_128461_("body")
                            );
                            if (i >= 2 && compoundTag1.m_128425_("radius", 3)) {
                                entry = new JournalBook.Entry(
                                    entry.id(),
                                    entry.kind(),
                                    entry.subject(),
                                    entry.label(),
                                    entry.x(),
                                    entry.z(),
                                    entry.body(),
                                    compoundTag1.m_128451_("radius")
                                );
                            }

                            explorationJournal.book.restore(entry);
                        }
                    } catch (IllegalArgumentException illegalArgumentException2) {
                    }
                }
            }

            if (i >= 2) {
                ListTag listTag2 = compoundTag.m_128437_("decodedRadio", 11);

                for (int l = 0; l < Math.min(4096, listTag2.size()); l++) {
                    try {
                        explorationJournal.book.restoreConsumedRadio(NbtUtils.m_129233_(listTag2.get(l)));
                    } catch (IllegalArgumentException illegalArgumentException) {
                    }
                }
            }

            return explorationJournal;
        } else {
            return explorationJournal;
        }
    }

    @Override
    public CompoundTag m_7176_(CompoundTag compoundTag) {
        compoundTag.m_128405_("version", 4);
        compoundTag.m_128365_("intercepts", this.comms.save());
        ListTag listTag = new ListTag();

        for (JournalBook.Entry entry : this.book.entries()) {
            CompoundTag compoundTag1 = new CompoundTag();
            compoundTag1.m_128362_("id", entry.id());
            compoundTag1.m_128359_("kind", entry.kind().name());
            if (entry.subject() != null) {
                compoundTag1.m_128362_("subject", entry.subject());
            }

            compoundTag1.m_128359_("label", entry.label());
            compoundTag1.m_128405_("x", entry.x());
            compoundTag1.m_128405_("z", entry.z());
            if (!entry.body().isBlank()) {
                compoundTag1.m_128359_("body", entry.body());
            }

            if (entry.kind() == JournalBook.Kind.RADIO) {
                compoundTag1.m_128405_("radius", entry.radius());
            }

            listTag.add(compoundTag1);
        }

        compoundTag.m_128365_("entries", listTag);
        ListTag listTag1 = new ListTag();

        for (UUID uUID1 : this.book.consumedRadio()) {
            listTag1.add(NbtUtils.m_129226_(uUID1));
        }

        compoundTag.m_128365_("decodedRadio", listTag1);
        compoundTag.m_128473_("archivedRadio");
        ListTag listTag2 = new ListTag();

        for (UUID uUID : this.book.retiredRadio()) {
            listTag2.add(NbtUtils.m_129226_(uUID));
        }

        compoundTag.m_128365_("retiredRadio", listTag2);
        return compoundTag;
    }

    private record RequestTimes(long open, long mutation) {
    }

    public record SearchArea(int x, int z, int radius) {
    }
}
