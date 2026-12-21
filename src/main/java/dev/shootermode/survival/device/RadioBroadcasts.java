package dev.shootermode.survival.device;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.shootermode.game.GameManager;
import dev.shootermode.net.Net;
import dev.shootermode.survival.HousingCacheSpots;
import dev.shootermode.survival.SurvivalEvents;
import dev.shootermode.survival.SurvivalLaunch;
import dev.shootermode.survival.SurvivalSites;
import dev.shootermode.survival.journal.ExplorationJournal;
import dev.shootermode.survival.npc.SurvivorOutpost;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraftforge.event.TickEvent.Phase;
import net.minecraftforge.event.TickEvent.ServerTickEvent;
import net.minecraftforge.event.entity.player.PlayerContainerEvent.Close;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber.Bus;

@EventBusSubscriber(modid = "shootermode", bus = Bus.FORGE)
public final class RadioBroadcasts extends SavedData {
    private static final String KEY = "shootermode_survival_relays";
    private static final int MAX_RELAYS = 512;
    private static final int RANGE = 96;
    private static final int MAX_DEPLETED = 8192;
    private static final int STATUS_BUDGET = 48;
    private static final int MAX_HINT_PLAYERS = 128;
    private static final String BARREL_MARK = "shootermode_radio_cache";
    private static final WeakHashMap<ServerPlayer, Long> LAST_REQUEST = new WeakHashMap<>();
    private final List<RadioBroadcasts.Relay> relays = new ArrayList<>();
    private final LinkedHashSet<UUID> depleted = new LinkedHashSet<>();
    private final LinkedHashMap<UUID, CacheSignalPolicy.HintHistory> hints = new LinkedHashMap<>(16, 0.75F, true);
    private int inspectionCursor;

    private static RadioBroadcasts data(ServerLevel serverLevel) {
        return serverLevel.m_8895_().m_164861_(RadioBroadcasts::load, RadioBroadcasts::new, "shootermode_survival_relays");
    }

    public static Optional<ItemStack> linkCache(ServerLevel serverLevel, BlockPos blockPos, BlockPos blockPos1, boolean bl) {
        if (!(blockPos.m_123331_(blockPos1) < 144.0)
            && !(blockPos.m_123331_(blockPos1) > 6400.0)
            && barrel(serverLevel, blockPos) != null
            && stocked(serverLevel, blockPos1)
            && !hasSourceAt(serverLevel, blockPos1)) {
            String string = bearing(blockPos, blockPos1);
            SurvivalDevices.Clue clue = new SurvivalDevices.Clue(
                "Переписка · " + author(blockPos),
                "Припасы перенесли " + string + " от ящика, где лежит этот КПК. " + (bl ? "Контейнер спрятан в листве." : "Ищи внутри здания.")
            );
            ItemStack itemStack = SurvivalDevices.cluePda(List.of(clue));
            return registerStock(serverLevel, blockPos1, bl) ? Optional.of(itemStack) : Optional.empty();
        } else {
            return Optional.empty();
        }
    }

    public static boolean hasSourceAt(ServerLevel serverLevel, BlockPos blockPos) {
        return data(serverLevel).relays.stream().anyMatch(relay -> relay.beacon().equals(blockPos) && relay.stash().equals(blockPos));
    }

    public static boolean registerStock(ServerLevel serverLevel, BlockPos blockPos, boolean bl) {
        BarrelBlockEntity barrelBlockEntity = barrel(serverLevel, blockPos);
        if (barrelBlockEntity != null && !barrelBlockEntity.m_7983_() && HousingCacheSpots.isCoveredStock(serverLevel, blockPos)) {
            RadioBroadcasts radioBroadcasts = data(serverLevel);
            Optional optional = radioBroadcasts.relays.stream().filter(relay -> relay.stash().equals(blockPos)).findFirst();
            if (optional.isPresent()) {
                return stocked(serverLevel, (RadioBroadcasts.Relay)optional.get());
            } else if (barrelBlockEntity.getPersistentData().m_128403_("shootermode_radio_cache")) {
                return false;
            } else {
                if (radioBroadcasts.relays.size() >= 512) {
                    radioBroadcasts.inspect(serverLevel, 512);
                }

                if (radioBroadcasts.relays.size() >= 512) {
                    return false;
                } else {
                    List list = radioBroadcasts.relays
                        .stream()
                        .filter(relay -> relay.beacon().equals(relay.stash()) && relay.stash().m_123331_(blockPos) <= 36864.0)
                        .map(RadioBroadcasts::dial)
                        .toList();
                    RadioStationPlan.Dial dial = RadioStationPlan.allocate(blockPos.m_123341_(), blockPos.m_123342_(), blockPos.m_123343_(), list);
                    radioBroadcasts.addTagged(barrelBlockEntity, blockPos, dial, bl);
                    return true;
                }
            }
        } else {
            return false;
        }
    }

    public static boolean canGroup(ServerLevel serverLevel, ServerPlayer serverPlayer, BlockPos blockPos) {
        if (!groupListener(serverLevel, serverPlayer)) {
            return false;
        } else {
            var list = groupReachable(serverLevel, serverPlayer);
            return list.size() == 1 && ((RadioBroadcasts.Relay)list.get(0)).stash().equals(blockPos);
        }
    }

    public static boolean inGroupRange(ServerPlayer serverPlayer, BlockPos blockPos) {
        return serverPlayer.m_20275_(blockPos.m_123341_() + 0.5, blockPos.m_123342_() + 0.5, blockPos.m_123343_() + 0.5) <= 8836.0;
    }

    public static boolean registerSatellite(ServerLevel serverLevel, BlockPos blockPos, ServerPlayer serverPlayer, List<BlockPos> list, boolean bl) {
        if (groupListener(serverLevel, serverPlayer)
            && !list.isEmpty()
            && list.size() <= 2
            && !list.contains(blockPos)
            && inGroupRange(serverPlayer, blockPos)
            && stocked(serverLevel, blockPos)
            && !hasSourceAt(serverLevel, blockPos)) {
            RadioBroadcasts radioBroadcasts = data(serverLevel);
            var list1 = groupReachable(serverLevel, serverPlayer);
            if (list1.size() != list.size()
                || list1.stream().anyMatch(relay -> !list.contains(relay.stash()))
                || list1.stream().anyMatch(relay -> !inGroupRange(serverPlayer, relay.stash()))) {
                return false;
            } else if (radioBroadcasts.relays.size() >= 512) {
                return false;
            } else {
                var list2 = radioBroadcasts.relays.stream().filter(relay -> relay.stash().m_123331_(blockPos) <= 36864.0).map(RadioBroadcasts::dial).toList();
                RadioStationPlan.Dial dial = RadioStationPlan.allocateSatellite(
                    blockPos.m_123341_(), blockPos.m_123342_(), blockPos.m_123343_(), list2, list1.stream().map(RadioBroadcasts::dial).toList()
                );
                if (dial == null) {
                    return false;
                } else {
                    BarrelBlockEntity barrelBlockEntity = barrel(serverLevel, blockPos);
                    if (barrelBlockEntity != null
                        && !barrelBlockEntity.m_7983_()
                        && !barrelBlockEntity.getPersistentData().m_128403_("shootermode_radio_cache")
                        && HousingCacheSpots.isCoveredStock(serverLevel, blockPos)) {
                        radioBroadcasts.addTagged(barrelBlockEntity, blockPos, dial, bl);
                        return true;
                    } else {
                        return false;
                    }
                }
            }
        } else {
            return false;
        }
    }

    private static boolean groupListener(ServerLevel serverLevel, ServerPlayer serverPlayer) {
        return serverPlayer.m_284548_() == serverLevel
            && serverLevel == serverLevel.m_7654_().m_129783_()
            && serverPlayer.m_6084_()
            && !serverPlayer.m_5833_()
            && !serverPlayer.m_7500_()
            && !GameManager.active()
            && !SurvivalLaunch.pending(serverPlayer)
            && SurvivalEvents.enabled(serverLevel.m_7654_());
    }

    private static List<RadioBroadcasts.Relay> groupReachable(ServerLevel serverLevel, ServerPlayer serverPlayer) {
        return data(serverLevel)
            .relays
            .stream()
            .filter(relay -> relay.beacon().equals(relay.stash()) && distance(serverPlayer, relay) <= 9216.0 && stocked(serverLevel, relay))
            .toList();
    }

    public static ItemStack pdaFor(ServerLevel serverLevel, BlockPos blockPos) {
        Optional optional = data(serverLevel)
            .relays
            .stream()
            .filter(relay1 -> relay1.beacon().equals(relay1.stash()))
            .filter(relay1 -> blockPos.m_123331_(relay1.stash()) >= 9.0 && blockPos.m_123331_(relay1.stash()) <= 9216.0)
            .filter(relay1 -> stocked(serverLevel, relay1))
            .min(Comparator.comparingDouble(relay1 -> blockPos.m_123331_(relay1.stash())));
        ArrayList arrayList = new ArrayList();
        if (optional.isPresent()) {
            RadioBroadcasts.Relay relay = (RadioBroadcasts.Relay)optional.get();
            arrayList.add(
                new SurvivalDevices.Clue(
                    "Переписка · " + author(blockPos), "Есть ящик с припасами " + bearing(blockPos, relay.stash()) + " от места, где лежал этот КПК."
                )
            );
            arrayList.add(
                new SurvivalDevices.Clue("Радиосеть · Отметка", "Поблизости есть передача. Перебирай каналы и вручную подстраивай частоту по индикатору.")
            );
        } else {
            arrayList.add(
                new SurvivalDevices.Clue(
                    "Переписка · " + author(blockPos),
                    "Здесь поблизости нет подтверждённого склада. Осматривай здания по пути; пробуй разные каналы и частоты вручную. Сохрани услышанную передачу, чтобы увидеть район в «Наводках»."
                )
            );
        }

        return SurvivalDevices.cluePda(arrayList);
    }

    public static void receive(ServerPlayer serverPlayer, JsonObject jsonObject) {
        Integer integer = integer(jsonObject, "seq");
        Integer integer1 = integer(jsonObject, "tune");
        Integer integer2 = integer(jsonObject, "channel");
        if (integer != null && integer1 != null && integer2 != null && integer >= 0 && integer1 >= 400 && integer1 <= 499 && integer2 >= 1 && integer2 <= 5) {
            ServerLevel serverLevel = serverPlayer.m_284548_();
            long l = serverLevel.m_46467_();
            Long long1 = LAST_REQUEST.get(serverPlayer);
            if (long1 == null || l < long1 || l - long1 >= 3L) {
                LAST_REQUEST.put(serverPlayer, l);
                boolean bl = requested(jsonObject, "listen");
                JsonObject jsonObject1 = new JsonObject();
                jsonObject1.addProperty("seq", integer);
                jsonObject1.addProperty("channel", integer2);
                jsonObject1.addProperty("tune", integer1);
                jsonObject1.addProperty("strength", 0);
                jsonObject1.addProperty("locked", false);
                jsonObject1.addProperty("quality", "none");
                jsonObject1.addProperty("id", "");
                jsonObject1.addProperty("status", "radio_unavailable");
                if (serverPlayer.m_6084_()
                    && !serverPlayer.m_5833_()
                    && !serverPlayer.m_7500_()
                    && serverLevel == serverLevel.m_7654_().m_129783_()
                    && !GameManager.active()
                    && !SurvivalLaunch.pending(serverPlayer)
                    && SurvivalEvents.enabled(serverLevel.m_7654_())
                    && (serverPlayer.m_21205_().m_150930_(SurvivalDevices.RADIO.get()) || serverPlayer.m_21206_().m_150930_(SurvivalDevices.RADIO.get()))) {
                    if (integer2 == 5) {
                        replyToPost(serverPlayer, integer1, bl, jsonObject1);
                        Net.toPlayer(serverPlayer, "survivalRadio", jsonObject1.toString());
                        return;
                    }

                    var list = data(serverLevel)
                        .relays
                        .stream()
                        .filter(relay2 -> relay2.beacon().equals(relay2.stash()) && relay2.channel() == integer2)
                        .filter(relay2 -> Math.abs(relay2.center() - integer1) <= 5 && distance(serverPlayer, relay2) <= 9216.0 && stocked(serverLevel, relay2))
                        .toList();
                    var list1 = list.stream()
                        .filter(relay2 -> !ExplorationJournal.hasRadioLead(serverPlayer, relay2.id()))
                        .map(relay2 -> new RadioReception.Carrier<>(relay2, relay2.channel(), relay2.center(), distance(serverPlayer, relay2)))
                        .toList();
                    RadioReception.Reading reading = RadioReception.atDial(integer2, integer1, list1, 96);
                    RadioReception.Grade grade = reading.grade();
                    RadioBroadcasts.Relay relay = (RadioBroadcasts.Relay)reading.station();
                    boolean bl1 = grade.recordable();
                    jsonObject1.addProperty("strength", reading.strength());
                    jsonObject1.addProperty("locked", bl1);
                    jsonObject1.addProperty("quality", grade.name().toLowerCase(Locale.ROOT));
                    jsonObject1.addProperty("status", RadioReception.signalStatus(grade));
                    if (bl1 && relay != null) {
                        jsonObject1.addProperty("id", relay.id().toString());
                        if (bl) {
                            int i = RadioReception.radius(grade, relay.id());
                            String string = strongestMessage(serverLevel, relay, serverPlayer.m_20183_());
                            boolean bl2 = ExplorationJournal.radioHeard(
                                serverPlayer, relay.id(), integer2, string, ExplorationJournal.cacheSearchArea(relay.stash(), i)
                            );
                            if (bl2) {
                                ExplorationJournal.recordIntercept(serverPlayer, relay.id(), "Перехват: схрон", string, "cache", integer2, integer1);
                                jsonObject1.addProperty("clip", "cache");
                                jsonObject1.addProperty("status", i == 0 ? "radio_saved_exact" : (i == 20 ? "radio_saved_near" : "radio_saved_wide"));
                            } else {
                                jsonObject1.addProperty("status", "radio_not_saved");
                            }

                            jsonObject1.addProperty("transcript", string);
                        }
                    } else if (bl && grade == RadioReception.Grade.NONE) {
                        for (RadioBroadcasts.Relay relay1 : list) {
                            if (relay1.channel() == integer2
                                && RadioReception.grade(Math.abs(relay1.center() - integer1)).recordable()
                                && ExplorationJournal.hasRadioLead(serverPlayer, relay1.id())) {
                                jsonObject1.addProperty("status", "radio_already_saved");
                                break;
                            }
                        }
                    }
                }

                Net.toPlayer(serverPlayer, "survivalRadio", jsonObject1.toString());
            }
        }
    }

    private static void replyToPost(ServerPlayer serverPlayer, int i, boolean bl, JsonObject jsonObject) {
        BlockPos blockPos = SurvivorOutpost.restoredRadioAnchor(serverPlayer.m_284548_());
        OutpostRadioDial.Reading reading = blockPos == null
            ? OutpostRadioDial.silent()
            : OutpostRadioDial.sample(i, serverPlayer.m_20275_(blockPos.m_123341_() + 0.5, blockPos.m_123342_() + 0.5, blockPos.m_123343_() + 0.5));
        RadioReception.Grade grade = reading.grade();
        jsonObject.addProperty("strength", reading.strength());
        jsonObject.addProperty("locked", grade.recordable());
        jsonObject.addProperty("quality", grade.name().toLowerCase(Locale.ROOT));
        jsonObject.addProperty("status", grade.recordable() ? "radio_post_ready" : RadioReception.signalStatus(grade));
        if (grade.recordable()) {
            jsonObject.addProperty("id", "field-post");
        }

        if (bl && grade.recordable()) {
            String string = SurvivorOutpost.radioReply(serverPlayer);
            if (string != null && !string.isBlank()) {
                jsonObject.addProperty("status", "radio_post_reply");
                jsonObject.addProperty("transcript", string);
                UUID uUID = UUID.nameUUIDFromBytes(("post:" + string).getBytes(StandardCharsets.UTF_8));
                if (ExplorationJournal.recordIntercept(serverPlayer, uUID, "Военный пост", string, "post", 5, i)) {
                    jsonObject.addProperty("clip", "post");
                }
            }
        }
    }

    private static RadioStationPlan.Dial dial(RadioBroadcasts.Relay relay) {
        return new RadioStationPlan.Dial(relay.channel(), relay.center());
    }

    private static String author(BlockPos blockPos) {
        String[] strings = new String[]{"Лена", "Рома", "Мира", "Илья"};
        return strings[Math.floorMod(blockPos.m_123341_() * 23 + blockPos.m_123343_(), strings.length)];
    }

    private static String strongestMessage(ServerLevel serverLevel, RadioBroadcasts.Relay relay, BlockPos blockPos) {
        double d = blockPos.m_123331_(relay.stash());
        String string = d <= 16.0 ? "совсем рядом с местом приёма" : bearing(blockPos, relay.stash()) + " от места приёма";
        return author(relay.beacon())
            + " на связи. Контейнер с припасами "
            + string
            + ". "
            + (relay.outdoor() ? "Осмотри укрытия и густую листву." : RadioReception.cacheHint(d))
            + vehicleClue(serverLevel, relay.stash());
    }

    private static boolean requested(JsonObject jsonObject, String string) {
        JsonElement jsonElement = jsonObject.get(string);
        return jsonElement != null && jsonElement.isJsonPrimitive() && jsonElement.getAsJsonPrimitive().isBoolean() && jsonElement.getAsBoolean();
    }

    private static String vehicleClue(ServerLevel serverLevel, BlockPos blockPos) {
        return SurvivalSites.lookup(serverLevel, blockPos, 145)
            .stream()
            .filter(site -> site.hasVehicle() && blockPos.m_123331_(site.anchor()) >= 144.0)
            .filter(site -> {
                Entity entity = serverLevel.m_8791_(site.vehicle());
                return entity != null && entity.m_6084_() && entity.m_20197_().isEmpty() && site.anchor().m_203193_(entity.m_20182_()) <= 324.0;
            })
            .min(Comparator.comparingDouble(site -> blockPos.m_123331_(site.anchor())))
            .map(site -> " Пустая техника замечена " + bearing(blockPos, site.anchor()) + " от ящика.")
            .orElse("");
    }

    private static double distance(ServerPlayer serverPlayer, RadioBroadcasts.Relay relay) {
        BlockPos blockPos = relay.beacon();
        return serverPlayer.m_20275_(blockPos.m_123341_() + 0.5, blockPos.m_123342_() + 0.5, blockPos.m_123343_() + 0.5);
    }

    private static BarrelBlockEntity barrel(ServerLevel serverLevel, BlockPos blockPos) {
        LevelChunk levelChunk = serverLevel.m_7726_().m_7131_(blockPos.m_123341_() >> 4, blockPos.m_123343_() >> 4);
        return levelChunk != null && levelChunk.m_7702_(blockPos) instanceof BarrelBlockEntity barrelBlockEntity ? barrelBlockEntity : null;
    }

    public static boolean depletedBarrel(ServerLevel serverLevel, BlockPos blockPos) {
        BarrelBlockEntity barrelBlockEntity = barrel(serverLevel, blockPos);
        return barrelBlockEntity != null && barrelBlockEntity.getPersistentData().m_128403_("shootermode_radio_cache") && barrelBlockEntity.m_7983_()
            ? data(serverLevel).depleted.contains(barrelBlockEntity.getPersistentData().m_128342_("shootermode_radio_cache"))
            : false;
    }

    private static boolean stocked(ServerLevel serverLevel, BlockPos blockPos) {
        BarrelBlockEntity barrelBlockEntity = barrel(serverLevel, blockPos);
        return barrelBlockEntity != null && !barrelBlockEntity.m_7983_();
    }

    private static CacheSignalPolicy.Presence presence(ServerLevel serverLevel, RadioBroadcasts.Relay relay) {
        BlockPos blockPos = relay.stash();
        LevelChunk levelChunk = serverLevel.m_7726_().m_7131_(blockPos.m_123341_() >> 4, blockPos.m_123343_() >> 4);
        if (levelChunk == null) {
            return CacheSignalPolicy.Presence.UNKNOWN;
        } else if (!levelChunk.m_8055_(blockPos).m_60713_(Blocks.f_50618_)) {
            return CacheSignalPolicy.Presence.DEPLETED;
        } else if (levelChunk.m_7702_(blockPos) instanceof BarrelBlockEntity barrelBlockEntity) {
            CompoundTag compoundTag = barrelBlockEntity.getPersistentData();
            boolean bl = compoundTag.m_128403_("shootermode_radio_cache");
            return CacheSignalPolicy.presence(
                true, true, true, !barrelBlockEntity.m_7983_(), relay.tagged(), bl, bl && compoundTag.m_128342_("shootermode_radio_cache").equals(relay.id())
            );
        } else {
            return CacheSignalPolicy.Presence.UNKNOWN;
        }
    }

    private static boolean stocked(ServerLevel serverLevel, RadioBroadcasts.Relay relay) {
        CacheSignalPolicy.Presence presence = presence(serverLevel, relay);
        return presence == CacheSignalPolicy.Presence.STOCKED || presence == CacheSignalPolicy.Presence.MIGRATE;
    }

    private void addTagged(BarrelBlockEntity barrelBlockEntity, BlockPos blockPos, RadioStationPlan.Dial dial, boolean bl) {
        UUID uUID = UUID.randomUUID();
        mark(barrelBlockEntity, uUID);
        this.relays.add(new RadioBroadcasts.Relay(blockPos.m_7949_(), blockPos.m_7949_(), dial.channel(), dial.frequency(), "", uUID, bl, true));
        this.m_77762_();
    }

    private static void mark(BarrelBlockEntity barrelBlockEntity, UUID uUID) {
        barrelBlockEntity.getPersistentData().m_128362_("shootermode_radio_cache", uUID);
        barrelBlockEntity.m_6596_();
    }

    private void inspect(ServerLevel serverLevel, int i) {
        int j = Math.min(i, this.relays.size());

        for (int k = 0; k < j && !this.relays.isEmpty(); k++) {
            this.inspectionCursor = Math.floorMod(this.inspectionCursor, this.relays.size());
            RadioBroadcasts.Relay relay = this.relays.get(this.inspectionCursor);
            CacheSignalPolicy.Presence presence = presence(serverLevel, relay);
            if (presence == CacheSignalPolicy.Presence.DEPLETED) {
                this.retire(this.inspectionCursor);
            } else {
                if (presence == CacheSignalPolicy.Presence.MIGRATE) {
                    BarrelBlockEntity barrelBlockEntity = barrel(serverLevel, relay.stash());
                    if (barrelBlockEntity != null) {
                        mark(barrelBlockEntity, relay.id());
                        this.relays.set(this.inspectionCursor, relay.taggedVersion());
                        this.m_77762_();
                    }
                }

                this.inspectionCursor++;
            }
        }
    }

    private void retire(int i) {
        UUID uUID = this.relays.remove(i).id();
        if (this.depleted.add(uUID) && this.depleted.size() > 8192) {
            this.depleted.remove(this.depleted.iterator().next());
        }

        this.m_77762_();
    }

    @SubscribeEvent
    public static void onCacheContainerClose(Close close) {
        if (close.getEntity() instanceof ServerPlayer serverPlayer
            && close.getContainer() instanceof ChestMenu chestMenu
            && chestMenu.m_39261_() instanceof BarrelBlockEntity barrelBlockEntity) {
            ServerLevel serverLevel = serverPlayer.m_284548_();
            if (groupListener(serverLevel, serverPlayer)) {
                CompoundTag compoundTag = barrelBlockEntity.getPersistentData();
                if (compoundTag.m_128403_("shootermode_radio_cache")) {
                    BlockPos blockPos = barrelBlockEntity.m_58899_();
                    if (barrel(serverLevel, blockPos) == barrelBlockEntity && barrelBlockEntity.m_7983_()) {
                        RadioBroadcasts radioBroadcasts = data(serverLevel);
                        UUID uUID = compoundTag.m_128342_("shootermode_radio_cache");

                        for (int i = 0; i < radioBroadcasts.relays.size(); i++) {
                            RadioBroadcasts.Relay relay = radioBroadcasts.relays.get(i);
                            if (relay.id().equals(uUID) && relay.stash().equals(blockPos)) {
                                radioBroadcasts.retire(i);
                                ExplorationJournal.radioDepleted(serverPlayer, uUID);
                                break;
                            }
                        }
                    }
                }
            }
        }
    }

    @SubscribeEvent
    public static void onSurvivalTick(ServerTickEvent serverTickEvent) {
        if (serverTickEvent.phase == Phase.END && !GameManager.active() && SurvivalEvents.enabled(serverTickEvent.getServer())) {
            ServerLevel serverLevel = serverTickEvent.getServer().m_129783_();
            long l = serverLevel.m_46467_();
            if (l % 20L == 0L && !serverLevel.m_6907_().isEmpty()) {
                RadioBroadcasts radioBroadcasts = data(serverLevel);
                radioBroadcasts.inspect(serverLevel, 48);

                for (ServerPlayer serverPlayer : serverLevel.m_6907_()) {
                    if (groupListener(serverLevel, serverPlayer)) {
                        if (!radioBroadcasts.depleted.isEmpty()) {
                            ExplorationJournal.reconcileDepletedRadio(serverPlayer, radioBroadcasts.depleted::contains);
                        }

                        radioBroadcasts.proximity(serverLevel, serverPlayer, l);
                    }
                }
            }
        }
    }

    private void proximity(ServerLevel serverLevel, ServerPlayer serverPlayer, long l) {
        UUID uUID = serverPlayer.m_20148_();
        CacheSignalPolicy.HintHistory hintHistory = this.hints.get(uUID);
        if (hintHistory == null || hintHistory.ready(l)) {
            RadioBroadcasts.Relay relay = null;
            double d = Double.POSITIVE_INFINITY;

            for (RadioBroadcasts.Relay relay1 : this.relays) {
                if (hintHistory == null || !hintHistory.seen(relay1.id())) {
                    BlockPos blockPos = relay1.stash();
                    if (!(Math.abs(serverPlayer.m_20185_() - blockPos.m_123341_()) > 80.0)
                        && !(Math.abs(serverPlayer.m_20189_() - blockPos.m_123343_()) > 80.0)) {
                        ExplorationJournal.SearchArea searchArea = ExplorationJournal.cacheSearchArea(blockPos, 45);
                        if (searchArea != null
                            && CacheSignalPolicy.nearArea(
                                serverPlayer.m_20185_(), serverPlayer.m_20186_(), serverPlayer.m_20189_(), searchArea.x(), searchArea.z(), blockPos.m_123342_()
                            )) {
                            double e = distance(serverPlayer, relay1);
                            if (!(e > d) && stocked(serverLevel, relay1)) {
                                relay = relay1;
                                d = e;
                            }
                        }
                    }
                }
            }

            if (relay != null) {
                if (hintHistory == null) {
                    if (this.hints.size() >= 128) {
                        this.hints.remove(this.hints.keySet().iterator().next());
                    }

                    hintHistory = new CacheSignalPolicy.HintHistory();
                    this.hints.put(uUID, hintHistory);
                }

                if (hintHistory.claim(relay.id(), l)) {
                    serverPlayer.m_213846_(Component.m_237113_(hintHistory.nextFragment(serverLevel.f_46441_.m_188503_(5))));
                }
            }
        }
    }

    private static Integer integer(JsonObject jsonObject, String string) {
        try {
            JsonElement jsonElement = jsonObject.get(string);
            return jsonElement != null && jsonElement.isJsonPrimitive() && jsonElement.getAsJsonPrimitive().isNumber()
                ? jsonElement.getAsBigDecimal().intValueExact()
                : null;
        } catch (NumberFormatException | ArithmeticException arithmeticException) {
            return null;
        }
    }

    private static String bearing(BlockPos blockPos, BlockPos blockPos1) {
        int i = blockPos1.m_123341_() - blockPos.m_123341_();
        int j = blockPos1.m_123343_() - blockPos.m_123343_();
        String string = i > 0 ? "восток" : "запад";
        String string1 = j > 0 ? "юг" : "север";
        if (Math.abs(i) * 2 < Math.abs(j)) {
            return "на " + string1;
        } else {
            return Math.abs(j) * 2 < Math.abs(i) ? "на " + string : "на " + (j > 0 ? "юго-" : "северо-") + string;
        }
    }

    private static RadioBroadcasts load(CompoundTag compoundTag) {
        RadioBroadcasts radioBroadcasts = new RadioBroadcasts();
        ListTag listTag = compoundTag.m_128437_("Depleted", 11);

        for (int i = Math.max(0, listTag.size() - 8192); i < listTag.size(); i++) {
            try {
                radioBroadcasts.depleted.add(NbtUtils.m_129233_(listTag.get(i)));
            } catch (IllegalArgumentException illegalArgumentException) {
            }
        }

        ListTag listTag1 = compoundTag.m_128437_("Relays", 10);

        for (int j = 0; j < Math.min(512, listTag1.size()); j++) {
            CompoundTag compoundTag1 = listTag1.m_128728_(j);
            BlockPos blockPos = BlockPos.m_122022_(compoundTag1.m_128454_("Beacon"));
            BlockPos blockPos1 = BlockPos.m_122022_(compoundTag1.m_128454_("Stash"));
            int k = compoundTag1.m_128451_("Center");
            int l = compoundTag1.m_128451_("Channel");
            if (k >= 400 && k <= 499 && l >= 1 && l <= 4 && blockPos.equals(blockPos1)) {
                UUID uUID = compoundTag1.m_128403_("Id") ? compoundTag1.m_128342_("Id") : UUID.randomUUID();
                if (!radioBroadcasts.depleted.contains(uUID)) {
                    radioBroadcasts.relays
                        .add(
                            new RadioBroadcasts.Relay(
                                blockPos,
                                blockPos1,
                                l,
                                k,
                                bearing(blockPos, blockPos1),
                                uUID,
                                compoundTag1.m_128471_("Outdoor"),
                                compoundTag1.m_128471_("Tagged")
                            )
                        );
                }
            }
        }

        return radioBroadcasts;
    }

    @Override
    public CompoundTag m_7176_(CompoundTag compoundTag) {
        ListTag listTag = new ListTag();

        for (RadioBroadcasts.Relay relay : this.relays) {
            CompoundTag compoundTag1 = new CompoundTag();
            compoundTag1.m_128356_("Beacon", relay.beacon().m_121878_());
            compoundTag1.m_128356_("Stash", relay.stash().m_121878_());
            compoundTag1.m_128405_("Channel", relay.channel());
            compoundTag1.m_128405_("Center", relay.center());
            compoundTag1.m_128362_("Id", relay.id());
            if (relay.outdoor()) {
                compoundTag1.m_128379_("Outdoor", true);
            }

            if (relay.tagged()) {
                compoundTag1.m_128379_("Tagged", true);
            }

            listTag.add(compoundTag1);
        }

        compoundTag.m_128365_("Relays", listTag);
        ListTag listTag1 = new ListTag();

        for (UUID uUID : this.depleted) {
            listTag1.add(NbtUtils.m_129226_(uUID));
        }

        compoundTag.m_128365_("Depleted", listTag1);
        return compoundTag;
    }

    private record Relay(BlockPos beacon, BlockPos stash, int channel, int center, String bearing, UUID id, boolean outdoor, boolean tagged) {
        RadioBroadcasts.Relay taggedVersion() {
            return new RadioBroadcasts.Relay(this.beacon, this.stash, this.channel, this.center, this.bearing, this.id, this.outdoor, true);
        }
    }
}
