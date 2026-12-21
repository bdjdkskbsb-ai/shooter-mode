package dev.shootermode.game;

import dev.shootermode.ShooterMod;
import dev.shootermode.data.MapData;
import dev.shootermode.data.Settings;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.Map.Entry;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Entity.RemovalReason;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import net.minecraftforge.event.level.ChunkEvent.Load;
import net.minecraftforge.event.level.ChunkEvent.Unload;
import net.minecraftforge.eventbus.api.SubscribeEvent;

public final class MapRestore {
    private static final int MAX_CHUNKS = 9000;
    private static final int CAPTURE_PER_TICK = 40;
    private static final int RESTORE_PER_TICK = 8;
    private static boolean capturing;
    private static boolean restoring;
    private static boolean warnedLimit;
    private static final Map<MapRestore.Key, MapRestore.Snap> SNAPS = new HashMap<>();
    private static final ArrayDeque<MapRestore.Key> PENDING = new ArrayDeque<>();
    private static final Set<MapRestore.Key> QUEUED = new HashSet<>();
    private static final Map<UUID, MapRestore.Orig> ORIG_ENTITIES = new HashMap<>();
    private static final Set<UUID> NEW_ENTITIES = new HashSet<>();
    private static ArrayDeque<MapRestore.Key> restoreQueue = new ArrayDeque<>();
    private static int totalChunks;
    private static int doneChunks;
    private static int restoredBlocks;
    private static int restoredEntities;
    private static int removedEntities;

    private MapRestore() {
    }

    public static boolean capturing() {
        return capturing;
    }

    public static boolean restoring() {
        return restoring;
    }

    public static int lastRestoredBlocks() {
        return restoredBlocks;
    }

    public static int capturedChunks() {
        return SNAPS.size();
    }

    public static String status() {
        if (restoring) {
            return "восстановление карты: " + doneChunks + "/" + totalChunks;
        } else {
            return capturing ? "карта сохранена: чанков " + SNAPS.size() : "";
        }
    }

    public static void begin() {
        if (GameManager.server != null && Settings.bool("restoreMap") && !restoring) {
            clear();
            capturing = true;
            int i = GameManager.server.m_6846_().m_11312_() + 2;

            for (ServerPlayer serverPlayer : GameManager.server.m_6846_().m_11314_()) {
                ChunkPos chunkPos = serverPlayer.m_146902_();

                for (int j = -i; j <= i; j++) {
                    for (int k = -i; k <= i; k++) {
                        enqueue(new MapRestore.Key(serverPlayer.m_9236_().m_46472_(), ChunkPos.m_45589_(chunkPos.f_45578_ + j, chunkPos.f_45579_ + k)));
                    }
                }
            }

            MapData mapData = MapData.get();
            var arrayList = new ArrayList<>(mapData.spawns0);
            arrayList.addAll(mapData.spawns1);

            for (MapData.CapPoint capPoint : mapData.points) {
                arrayList.add(capPoint.pos);
            }

            for (MapData.Pos pos : arrayList) {
                ServerLevel serverLevel1 = GameManager.server.m_129880_(ResourceKey.m_135785_(Registries.f_256858_, new ResourceLocation(pos.dim)));
                if (serverLevel1 != null) {
                    int l = (int)Math.floor(pos.x) >> 4;
                    int m = (int)Math.floor(pos.z) >> 4;

                    for (int n = -4; n <= 4; n++) {
                        for (int o = -4; o <= 4; o++) {
                            enqueue(new MapRestore.Key(serverLevel1.m_46472_(), ChunkPos.m_45589_(l + n, m + o)));
                        }
                    }
                }
            }

            for (ServerLevel serverLevel : GameManager.server.m_129785_()) {
                for (Entity entity : serverLevel.m_8583_()) {
                    recordOriginal(serverLevel, entity);
                }
            }

            processPending(40);
            ShooterMod.LOGGER.info("[MapRestore] сохранение карты начато, техника: {}", ORIG_ENTITIES.size());
        }
    }

    public static void flush() {
        if (capturing) {
            processPending(Integer.MAX_VALUE);
        }
    }

    private static void enqueue(MapRestore.Key key) {
        if (!SNAPS.containsKey(key) && QUEUED.add(key)) {
            PENDING.add(key);
        }
    }

    private static void processPending(int i) {
        while (i > 0 && !PENDING.isEmpty()) {
            MapRestore.Key key = PENDING.poll();
            QUEUED.remove(key);
            if (!SNAPS.containsKey(key)) {
                ServerLevel serverLevel = GameManager.server.m_129880_(key.dim());
                if (serverLevel != null) {
                    LevelChunk levelChunk = serverLevel.m_7726_().m_7131_(key.x(), key.z());
                    if (levelChunk != null) {
                        if (SNAPS.size() >= 9000) {
                            if (!warnedLimit) {
                                warnedLimit = true;
                                ShooterMod.LOGGER.warn("[MapRestore] достигнут предел {} чанков, дальше карта не сохраняется", 9000);
                            }

                            PENDING.clear();
                            QUEUED.clear();
                            return;
                        }

                        SNAPS.put(key, capture(levelChunk));
                        i--;
                    }
                }
            }
        }
    }

    private static MapRestore.Snap capture(LevelChunk levelChunk) {
        LevelChunkSection[] levelChunkSections = levelChunk.m_7103_();
        MapRestore.Snap snap = new MapRestore.Snap(levelChunkSections.length);

        for (int i = 0; i < levelChunkSections.length; i++) {
            snap.states[i] = levelChunkSections[i].m_63019_().m_199931_();
            snap.air[i] = levelChunkSections[i].m_188008_();
        }

        for (BlockPos blockPos : new ArrayList<>(levelChunk.m_5928_())) {
            BlockEntity blockEntity = levelChunk.m_7702_(blockPos);
            if (blockEntity != null) {
                try {
                    snap.blockEntities.put(blockPos.m_7949_(), blockEntity.m_187480_());
                } catch (RuntimeException runtimeException) {
                }
            }
        }

        return snap;
    }

    private static boolean differs(MapRestore.Snap snap, LevelChunk levelChunk) {
        LevelChunkSection[] levelChunkSections = levelChunk.m_7103_();

        for (int i = 0; i < snap.states.length && i < levelChunkSections.length; i++) {
            PalettedContainer palettedContainer = snap.states[i];
            LevelChunkSection levelChunkSection = levelChunkSections[i];
            if (!snap.air[i] || !levelChunkSection.m_188008_()) {
                for (int j = 0; j < 16; j++) {
                    for (int k = 0; k < 16; k++) {
                        for (int l = 0; l < 16; l++) {
                            if (palettedContainer.m_63087_(l, j, k) != levelChunkSection.m_62982_(l, j, k)) {
                                return true;
                            }
                        }
                    }
                }
            }
        }

        return false;
    }

    @SubscribeEvent
    public static void onChunkLoad(Load load) {
        if (capturing && load.getLevel() instanceof ServerLevel serverLevel && load.getChunk() instanceof LevelChunk) {
            enqueue(new MapRestore.Key(serverLevel.m_46472_(), load.getChunk().m_7697_().m_45588_()));
        }
    }

    @SubscribeEvent
    public static void onChunkUnload(Unload unload) {
        if (capturing && unload.getLevel() instanceof ServerLevel serverLevel && unload.getChunk() instanceof LevelChunk levelChunk) {
            MapRestore.Snap snap = SNAPS.get(new MapRestore.Key(serverLevel.m_46472_(), levelChunk.m_7697_().m_45588_()));
            if (snap != null && !snap.dirty && differs(snap, levelChunk)) {
                snap.dirty = true;
            }
        }
    }

    @SubscribeEvent
    public static void onEntityJoin(EntityJoinLevelEvent entityJoinLevelEvent) {
        if (capturing && entityJoinLevelEvent.getLevel() instanceof ServerLevel serverLevel && tracked(entityJoinLevelEvent.getEntity())) {
            if (entityJoinLevelEvent.loadedFromDisk()) {
                recordOriginal(serverLevel, entityJoinLevelEvent.getEntity());
            } else {
                NEW_ENTITIES.add(entityJoinLevelEvent.getEntity().m_20148_());
            }
        }
    }

    @SubscribeEvent
    public static void onEntityLeave(EntityLeaveLevelEvent entityLeaveLevelEvent) {
        if (capturing && !NEW_ENTITIES.isEmpty()) {
            RemovalReason removalReason = entityLeaveLevelEvent.getEntity().m_146911_();
            if (removalReason != null && removalReason.m_146965_()) {
                NEW_ENTITIES.remove(entityLeaveLevelEvent.getEntity().m_20148_());
            }
        }
    }

    private static boolean tracked(Entity entity) {
        return !(entity instanceof Player) && !(entity instanceof LivingEntity);
    }

    private static boolean restorable(Entity entity) {
        return tracked(entity)
            && !entity.m_20159_()
            && !(entity instanceof ItemEntity)
            && !(entity instanceof ExperienceOrb)
            && !(entity instanceof Projectile)
            && !(entity instanceof PrimedTnt)
            && !(entity instanceof FallingBlockEntity)
            && !(entity instanceof AreaEffectCloud);
    }

    private static void recordOriginal(ServerLevel serverLevel, Entity entity) {
        if (restorable(entity) && !ORIG_ENTITIES.containsKey(entity.m_20148_())) {
            CompoundTag compoundTag = new CompoundTag();

            try {
                if (entity.m_20223_(compoundTag)) {
                    ORIG_ENTITIES.put(entity.m_20148_(), new MapRestore.Orig(serverLevel.m_46472_(), compoundTag));
                }
            } catch (RuntimeException runtimeException) {
                ShooterMod.LOGGER.warn("[MapRestore] не удалось сохранить сущность {}", entity.m_6095_());
            }
        }
    }

    public static void beginRestore() {
        if (capturing) {
            flush();
            capturing = false;
            restoring = true;
            restoreQueue = new ArrayDeque<>(SNAPS.keySet());
            totalChunks = restoreQueue.size();
            doneChunks = 0;
            restoredBlocks = 0;
            restoredEntities = 0;
            removedEntities = 0;
            ShooterMod.LOGGER.info("[MapRestore] восстановление: чанков {}", totalChunks);
        }
    }

    public static void tick() {
        if (GameManager.server != null) {
            if (capturing) {
                processPending(40);
            }

            if (restoring) {
                step(8);
            }
        }
    }

    public static void finishNow() {
        if (capturing) {
            beginRestore();
        }

        int i = 0;

        while (restoring && i++ < 100000) {
            step(64);
        }
    }

    private static void step(int i) {
        while (i > 0 && !restoreQueue.isEmpty()) {
            MapRestore.Key key = restoreQueue.poll();
            i--;
            doneChunks++;
            MapRestore.Snap snap = SNAPS.get(key);
            ServerLevel serverLevel = GameManager.server.m_129880_(key.dim());
            if (snap != null && serverLevel != null) {
                boolean bl = serverLevel.m_7726_().m_7131_(key.x(), key.z()) != null;
                if (bl || snap.dirty) {
                    try {
                        LevelChunk levelChunk = serverLevel.m_6325_(key.x(), key.z());
                        restoredBlocks = restoredBlocks + restoreChunk(serverLevel, levelChunk, snap);
                    } catch (RuntimeException runtimeException) {
                        ShooterMod.LOGGER.error("[MapRestore] ошибка восстановления чанка " + key.x() + "," + key.z(), (Throwable)runtimeException);
                    }
                }
            }
        }

        if (restoreQueue.isEmpty()) {
            if (GameManager.state == GameManager.State.IDLE) {
                try {
                    restoreEntities();
                } catch (RuntimeException runtimeException1) {
                    ShooterMod.LOGGER.error("[MapRestore] ошибка восстановления сущностей", (Throwable)runtimeException1);
                }

                ShooterMod.LOGGER
                    .info(
                        "[MapRestore] карта восстановлена: блоков {}, техники возвращено {}, лишнего удалено {}",
                        restoredBlocks,
                        restoredEntities,
                        removedEntities
                    );
                MutableComponent mutableComponent = Component.m_237113_("Карта восстановлена (блоков: " + restoredBlocks + ").")
                    .m_130940_(ChatFormatting.GREEN);

                for (ServerPlayer serverPlayer : GameManager.server.m_6846_().m_11314_()) {
                    if (serverPlayer.m_20310_(2)) {
                        serverPlayer.m_213846_(mutableComponent);
                    }
                }

                clear();
            }
        }
    }

    private static int restoreChunk(ServerLevel serverLevel, LevelChunk levelChunk, MapRestore.Snap snap) {
        int i = 0;
        ChunkPos chunkPos = levelChunk.m_7697_();
        LevelChunkSection[] levelChunkSections = levelChunk.m_7103_();
        HashSet hashSet = new HashSet();

        for (int j = 0; j < snap.states.length && j < levelChunkSections.length; j++) {
            PalettedContainer palettedContainer = snap.states[j];
            LevelChunkSection levelChunkSection = levelChunkSections[j];
            if (!snap.air[j] || !levelChunkSection.m_188008_()) {
                int k = levelChunk.m_151568_(j) << 4;

                for (int l = 0; l < 16; l++) {
                    for (int m = 0; m < 16; m++) {
                        for (int n = 0; n < 16; n++) {
                            BlockState blockState = (BlockState)palettedContainer.m_63087_(n, l, m);
                            if (blockState != levelChunkSection.m_62982_(n, l, m)) {
                                BlockPos blockPos = new BlockPos(chunkPos.m_45604_() + n, k + l, chunkPos.m_45605_() + m);
                                serverLevel.m_7731_(blockPos, blockState, 50);
                                hashSet.add(blockPos);
                                i++;
                            }
                        }
                    }
                }
            }
        }

        for (Entry entry : snap.blockEntities.entrySet()) {
            BlockPos blockPos1 = (BlockPos)entry.getKey();
            BlockEntity blockEntity = serverLevel.m_7702_(blockPos1);
            if (blockEntity != null) {
                try {
                    if (hashSet.contains(blockPos1) || !blockEntity.m_187480_().equals(entry.getValue())) {
                        blockEntity.m_142466_((CompoundTag)entry.getValue());
                        blockEntity.m_6596_();
                        BlockState blockState1 = serverLevel.m_8055_(blockPos1);
                        serverLevel.m_7260_(blockPos1, blockState1, blockState1, 3);
                    }
                } catch (RuntimeException runtimeException) {
                }
            }
        }

        return i;
    }

    private static void restoreEntities() {
        for (ServerLevel serverLevel : GameManager.server.m_129785_()) {
            ArrayList<Entity> arrayList = new ArrayList<>();

            for (Entity entity : serverLevel.m_8583_()) {
                if (tracked(entity) && NEW_ENTITIES.contains(entity.m_20148_()) && !ORIG_ENTITIES.containsKey(entity.m_20148_())) {
                    arrayList.add(entity);
                }
            }

            for (Entity entity2 : arrayList) {
                entity2.m_146870_();
                removedEntities++;
            }
        }

        for (Entry entry : ORIG_ENTITIES.entrySet()) {
            MapRestore.Orig orig = (MapRestore.Orig)entry.getValue();
            ServerLevel serverLevel1 = GameManager.server.m_129880_(orig.dim());
            if (serverLevel1 != null) {
                ListTag listTag = orig.tag().m_128437_("Pos", 6);
                if (listTag.size() >= 3) {
                    BlockPos blockPos = BlockPos.m_274561_(listTag.m_128772_(0), listTag.m_128772_(1), listTag.m_128772_(2));
                    if (serverLevel1.m_46805_(blockPos)) {
                        Entity entity1 = serverLevel1.m_8791_((UUID)entry.getKey());
                        if (entity1 != null) {
                            entity1.m_146870_();
                        }

                        Optional optional = EntityType.m_20642_(orig.tag().m_6426_(), serverLevel1);
                        if (optional.isPresent() && serverLevel1.m_7967_((Entity)optional.get())) {
                            restoredEntities++;
                        } else {
                            ShooterMod.LOGGER.warn("[MapRestore] не удалось вернуть сущность {}", orig.tag().m_128461_("id"));
                        }
                    }
                }
            }
        }
    }

    private static void clear() {
        capturing = false;
        restoring = false;
        warnedLimit = false;
        SNAPS.clear();
        PENDING.clear();
        QUEUED.clear();
        ORIG_ENTITIES.clear();
        NEW_ENTITIES.clear();
        restoreQueue = new ArrayDeque<>();
    }

    private record Key(ResourceKey<Level> dim, long chunk) {
        int x() {
            return ChunkPos.m_45592_(this.chunk);
        }

        int z() {
            return ChunkPos.m_45602_(this.chunk);
        }
    }

    private record Orig(ResourceKey<Level> dim, CompoundTag tag) {
    }

    private static final class Snap {
        final PalettedContainer<BlockState>[] states;
        final boolean[] air;
        final Map<BlockPos, CompoundTag> blockEntities = new HashMap<>();
        boolean dirty;

        Snap(int i) {
            this.states = new PalettedContainer[i];
            this.air = new boolean[i];
        }
    }
}
