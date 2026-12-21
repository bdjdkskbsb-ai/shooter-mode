package dev.shootermode.survival;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap.Types;
import net.minecraftforge.registries.ForgeRegistries;

public final class TerrainSurvey {
    private static final int PROBES = 18;
    private static final int CAP = 3072;
    private static final long TTL = 12000L;
    private static final Direction[] SIDES = new Direction[]{Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
    private final LinkedHashMap<TerrainSurvey.Key, TerrainSurvey.Found> known = new LinkedHashMap<>();
    private final Random random = new Random();
    private long cursor;
    private final Map<UUID, TerrainSurvey.Heading> headings = new HashMap<>();

    private ExplorationCadence.Point probe(BlockPos blockPos, int i, int j, long l) {
        return ExplorationCadence.sample(blockPos.m_123341_(), blockPos.m_123343_(), i, j, l, this.random::nextInt);
    }

    public void tick(ServerLevel serverLevel, List<ServerPlayer> list) {
        long l = serverLevel.m_46467_();
        if (!list.isEmpty() && l % 5L == 0L) {
            HashSet hashSet = new HashSet();

            for (ServerPlayer serverPlayer : list) {
                hashSet.add(serverPlayer.m_20148_());
                BlockPos blockPos = serverPlayer.m_20183_();
                TerrainSurvey.Heading heading = this.headings.get(serverPlayer.m_20148_());
                if (heading == null
                    || !ExplorationCadence.inBand(blockPos.m_123341_(), blockPos.m_123343_(), heading.last.m_123341_(), heading.last.m_123343_(), 0, 48)) {
                    this.headings.put(serverPlayer.m_20148_(), new TerrainSurvey.Heading(blockPos, 0, 0, l));
                } else if (blockPos.m_123341_() != heading.last.m_123341_() || blockPos.m_123343_() != heading.last.m_123343_()) {
                    this.headings
                        .put(
                            serverPlayer.m_20148_(),
                            new TerrainSurvey.Heading(
                                blockPos,
                                Integer.compare(blockPos.m_123341_(), heading.last.m_123341_()),
                                Integer.compare(blockPos.m_123343_(), heading.last.m_123343_()),
                                l
                            )
                        );
                }
            }

            this.headings.keySet().retainAll(hashSet);

            for (int j = 0; j < 18; j++) {
                ServerPlayer serverPlayer1 = (ServerPlayer)list.get(Math.floorMod(this.cursor++, list.size()));
                if (serverPlayer1.m_284548_() == serverLevel && serverPlayer1.m_6084_() && !serverPlayer1.m_5833_()) {
                    BlockPos blockPos4 = serverPlayer1.m_20183_();
                    TerrainSurvey.Heading heading1 = this.headings.get(serverPlayer1.m_20148_());
                    boolean bl = l - heading1.movedAt <= 25L;
                    ExplorationCadence.Point point = this.probe(blockPos4, bl ? heading1.x : 0, bl ? heading1.z : 0, this.cursor / list.size());
                    if (ExplorationCadence.inBand(point.x(), point.z(), blockPos4.m_123341_(), blockPos4.m_123343_(), 0, 128)) {
                        BlockPos blockPos1 = surface(serverLevel, point.x(), point.z());
                        if (blockPos1 != null) {
                            BlockPos blockPos2 = blockPos1;
                            if (blockPos1.m_123342_() > blockPos4.m_123342_() + 2) {
                                for (int i = 3; i <= 8; i++) {
                                    BlockPos blockPos3 = blockPos1.m_6625_(i);
                                    if (Math.abs(blockPos3.m_123342_() - blockPos4.m_123342_()) < Math.abs(blockPos2.m_123342_() - blockPos4.m_123342_())
                                        && stand(serverLevel, blockPos3)
                                        && paving(state(serverLevel, blockPos3.m_7495_()))) {
                                        blockPos2 = blockPos3;
                                        break;
                                    }
                                }
                            }

                            if (Math.abs(blockPos2.m_123342_() - blockPos4.m_123342_()) <= 30 && stand(serverLevel, blockPos2)) {
                                Direction direction = classifyExit(serverLevel, blockPos2);
                                TerrainSurvey.Kind kind = classify(serverLevel, blockPos2, direction);
                                TerrainSurvey.Key key = new TerrainSurvey.Key(serverLevel.m_46472_(), blockPos2);
                                this.known.remove(key);
                                this.known.put(key, new TerrainSurvey.Found(blockPos2, direction, kind, blockPos2.equals(blockPos1), l));
                                if (this.known.size() > 3072) {
                                    this.known.remove(this.known.keySet().iterator().next());
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    public void clear() {
        this.known.clear();
        this.headings.clear();
        this.cursor = 0L;
    }

    public List<SurvivalPlacement.Pad> vehiclePads(ServerLevel serverLevel, BlockPos blockPos, int i, int j) {
        return this.find(
                serverLevel,
                blockPos,
                i,
                j,
                found -> found.exit != null && Math.abs(found.point.m_123342_() - blockPos.m_123342_()) <= 8,
                found -> stand(serverLevel, found.point) && paving(state(serverLevel, found.point.m_7495_())) && apron(serverLevel, found.point, found.exit)
            )
            .stream()
            .map(found -> new SurvivalPlacement.Pad(found.point, found.exit))
            .toList();
    }

    public List<BlockPos> outdoorMobSpots(ServerLevel serverLevel, BlockPos blockPos, int i, int j) {
        return this.find(
                serverLevel, blockPos, i, j, TerrainSurvey.Found::outdoor, found -> loadedSurface(serverLevel, found.point) && stand(serverLevel, found.point)
            )
            .stream()
            .map(TerrainSurvey.Found::point)
            .toList();
    }

    public List<BlockPos> pointsOfInterest(ServerLevel serverLevel, BlockPos blockPos, int i, int j) {
        return this.candidates(serverLevel, blockPos, i, j, false).stream().map(TerrainSurvey.Candidate::point).toList();
    }

    public List<TerrainSurvey.Candidate> candidates(ServerLevel serverLevel, BlockPos blockPos, int i, int j, boolean bl) {
        if (bl) {
            return this.find(
                    serverLevel,
                    blockPos,
                    i,
                    j,
                    found1 -> found1.kind != null && found1.exit != null && Math.abs(found1.point.m_123342_() - blockPos.m_123342_()) <= 8,
                    found1 -> stand(serverLevel, found1.point) && apron(serverLevel, found1.point, found1.exit)
                )
                .stream()
                .map(found1 -> new TerrainSurvey.Candidate(found1.kind, found1.point, found1.exit))
                .toList();
        } else {
            int k = Math.min(18, j);
            if (k <= 0) {
                return List.of();
            } else {
                ArrayList<TerrainSurvey.Candidate> arrayList = new ArrayList<>();

                for (TerrainSurvey.Found found : this.find(
                    serverLevel,
                    blockPos,
                    i,
                    16,
                    found1 -> found1.kind != null && found1.kind != TerrainSurvey.Kind.ROAD && Math.abs(found1.point.m_123342_() - blockPos.m_123342_()) <= 8,
                    found1 -> stand(serverLevel, found1.point) && sideAccess(serverLevel, found1.point)
                )) {
                    if (IndoorLootSpots.isIndoor(serverLevel, found.point)) {
                        arrayList.add(new TerrainSurvey.Candidate(found.kind, found.point, null));
                    }

                    if (arrayList.size() >= k) {
                        return List.copyOf(arrayList);
                    }
                }

                for (BlockPos blockPos1 : IndoorLootSpots.near(serverLevel, blockPos, 14, Math.min(48, i), k - arrayList.size())) {
                    if (arrayList.stream().noneMatch(candidate -> candidate.point().equals(blockPos1))) {
                        arrayList.add(new TerrainSurvey.Candidate(TerrainSurvey.Kind.POI, blockPos1, null));
                    }

                    if (arrayList.size() >= k) {
                        break;
                    }
                }

                return List.copyOf(arrayList);
            }
        }
    }

    private static Direction classifyExit(ServerLevel serverLevel, BlockPos blockPos) {
        if (!paving(state(serverLevel, blockPos.m_7495_()))) {
            return null;
        } else {
            int i = serverLevel.f_46441_.m_188503_(SIDES.length);

            for (int j = 0; j < SIDES.length; j++) {
                Direction direction = SIDES[(i + j) % SIDES.length];
                if (apron(serverLevel, blockPos, direction)) {
                    return direction;
                }
            }

            return null;
        }
    }

    private static TerrainSurvey.Kind classify(ServerLevel serverLevel, BlockPos blockPos, Direction direction) {
        boolean bl = paving(state(serverLevel, blockPos.m_7495_()));
        boolean bl1 = edge(serverLevel, blockPos);
        if (!bl && !bl1) {
            return null;
        } else {
            int i = 0;
            int j = 0;
            int k = 0;
            BlockPos blockPos1 = surface(serverLevel, blockPos.m_123341_(), blockPos.m_123343_());
            boolean bl2 = blockPos1 != null && blockPos1.m_123342_() >= blockPos.m_123342_() + 3;

            for (Direction direction1 : SIDES) {
                for (int l : new int[]{2, 4}) {
                    BlockPos blockPos2 = blockPos.m_5484_(direction1, l);

                    for (int m = 0; m <= 1; m++) {
                        String string = blockName(state(serverLevel, blockPos2.m_6630_(m)));
                        if (string.contains("fuel_pump")
                            || string.contains("gas_pump")
                            || string.contains("charging_station")
                            || string.contains("filling_station")) {
                            j += 3;
                        }

                        if (string.contains("cauldron") || string.contains("dispenser")) {
                            j++;
                        }

                        if (string.contains("smithing_table")
                            || string.contains("furnace")
                            || string.contains("anvil")
                            || string.contains("workbench")
                            || string.contains("toolbox")
                            || string.contains("vehicle_assembling")) {
                            i++;
                        }

                        if (string.contains("barrel") || string.contains("crate") || string.contains("chest")) {
                            k++;
                        }
                    }
                }
            }

            if (bl && (j >= 3 || j >= 2 && bl2)) {
                return TerrainSurvey.Kind.SERVICE;
            } else if (bl && (bl1 || bl2) && i >= 1) {
                return TerrainSurvey.Kind.WORKSHOP;
            } else if ((bl1 || bl2) && k >= 2) {
                return TerrainSurvey.Kind.DEPOT;
            } else {
                return direction != null && !bl2 && !bl1 ? TerrainSurvey.Kind.ROAD : TerrainSurvey.Kind.POI;
            }
        }
    }

    private static String blockName(BlockState blockState) {
        if (blockState == null) {
            return "";
        } else {
            ResourceLocation resourceLocation = ForgeRegistries.BLOCKS.getKey(blockState.m_60734_());
            return resourceLocation == null ? "" : resourceLocation.m_135815_();
        }
    }

    List<BlockPos> companionSpots(ServerLevel serverLevel, BlockPos blockPos) {
        int[][] i = new int[][]{{4, 0}, {-4, 0}, {0, 4}, {0, -4}, {4, 4}, {-4, 4}, {4, -4}, {-4, -4}, {7, 0}, {0, 7}, {-7, 0}, {0, -7}};
        int j = serverLevel.f_46441_.m_188503_(i.length);
        ArrayList arrayList = new ArrayList(i.length);

        for (int k = 0; k < i.length; k++) {
            int[] l = i[(j + k) % i.length];
            BlockPos blockPos1 = surface(serverLevel, blockPos.m_123341_() + l[0], blockPos.m_123343_() + l[1]);
            if (blockPos1 != null
                && Math.abs(blockPos1.m_123342_() - blockPos.m_123342_()) <= 2
                && stand(serverLevel, blockPos1)
                && serverLevel.m_143340_(blockPos1)) {
                arrayList.add(blockPos1);
            }
        }

        return arrayList;
    }

    List<BlockPos> encounterSpots(ServerLevel serverLevel, ServerPlayer serverPlayer, Predicate<BlockPos> predicate) {
        BlockPos blockPos = serverPlayer.m_20183_();
        LinkedHashSet linkedHashSet = new LinkedHashSet();
        TerrainSurvey.Heading heading = this.headings.get(serverPlayer.m_20148_());
        boolean bl = heading != null && serverLevel.m_46467_() - heading.movedAt <= 25L;
        int i = bl ? heading.x : 0;
        int j = bl ? heading.z : 0;

        for (int k = 0; k < 28 && linkedHashSet.size() < 12; k++) {
            ExplorationCadence.Point point = this.probe(blockPos, i, j, k);
            if (ExplorationCadence.inBand(point.x(), point.z(), blockPos.m_123341_(), blockPos.m_123343_(), 32, 96)) {
                BlockPos blockPos1 = surface(serverLevel, point.x(), point.z());
                if (blockPos1 != null
                    && Math.abs(blockPos1.m_123342_() - blockPos.m_123342_()) <= 14
                    && stand(serverLevel, blockPos1)
                    && serverLevel.m_143340_(blockPos1)
                    && predicate.test(blockPos1)) {
                    linkedHashSet.add(blockPos1);
                }
            }
        }

        for (TerrainSurvey.Found found : this.find(
            serverLevel,
            blockPos,
            96,
            16,
            found1 -> found1.outdoor
                && ExplorationCadence.inBand(found1.point.m_123341_(), found1.point.m_123343_(), blockPos.m_123341_(), blockPos.m_123343_(), 32, 96)
                && predicate.test(found1.point),
            found1 -> loadedSurface(serverLevel, found1.point) && stand(serverLevel, found1.point) && serverLevel.m_143340_(found1.point)
        )) {
            linkedHashSet.add(found.point);
        }

        return List.copyOf(linkedHashSet);
    }

    List<TerrainSurvey.Candidate> opportunisticPads(ServerLevel serverLevel, ServerPlayer serverPlayer, Predicate<BlockPos> predicate) {
        BlockPos blockPos = serverPlayer.m_20183_();
        return this.find(
                serverLevel,
                blockPos,
                118,
                28,
                found -> found.exit != null
                    && found.kind != null
                    && Math.abs(found.point.m_123342_() - blockPos.m_123342_()) <= 8
                    && ExplorationCadence.inBand(found.point.m_123341_(), found.point.m_123343_(), blockPos.m_123341_(), blockPos.m_123343_(), 28, 118)
                    && predicate.test(found.point),
                found -> stand(serverLevel, found.point) && apron(serverLevel, found.point, found.exit)
            )
            .stream()
            .map(found -> new TerrainSurvey.Candidate(found.kind, found.point, found.exit))
            .toList();
    }

    List<SurvivalPlacement.Pad> fallbackPads(ServerLevel serverLevel, ServerPlayer serverPlayer, Predicate<BlockPos> predicate) {
        BlockPos blockPos = serverPlayer.m_20183_();
        TerrainSurvey.Heading heading = this.headings.get(serverPlayer.m_20148_());
        boolean bl = heading != null && serverLevel.m_46467_() - heading.movedAt <= 25L;
        int i = bl ? heading.x : 0;
        int j = bl ? heading.z : 0;
        ArrayList arrayList = new ArrayList();
        HashSet hashSet = new HashSet();

        for (int k = 0; k < 54 && arrayList.size() < 48; k++) {
            ExplorationCadence.Point point = this.probe(blockPos, i, j, k);
            if (ExplorationCadence.inBand(point.x(), point.z(), blockPos.m_123341_(), blockPos.m_123343_(), 28, 118)) {
                BlockPos blockPos1 = surface(serverLevel, point.x(), point.z());
                if (blockPos1 != null) {
                    BlockPos blockPos2 = null;
                    if (Math.abs(blockPos1.m_123342_() - blockPos.m_123342_()) <= 8 && stand(serverLevel, blockPos1)) {
                        blockPos2 = blockPos1;
                    }

                    for (int l : new int[]{0, -1, 1, -2, 2, -3, 3, -4, 4}) {
                        BlockPos blockPos3 = blockPos1.m_175288_(blockPos.m_123342_() + l);
                        if (blockPos3.m_123342_() >= blockPos1.m_123342_() - 12 && stand(serverLevel, blockPos3)) {
                            blockPos2 = blockPos3;
                            break;
                        }
                    }

                    if (blockPos2 != null && hashSet.add(blockPos2) && predicate.test(blockPos2)) {
                        int m = this.random.nextInt(SIDES.length);

                        for (int n = 0; n < SIDES.length; n++) {
                            Direction direction = SIDES[(m + n) % SIDES.length];
                            if (stand(serverLevel, blockPos2.m_5484_(direction, 4))) {
                                arrayList.add(new SurvivalPlacement.Pad(blockPos2, direction));
                            }
                        }
                    }
                }
            }
        }

        return List.copyOf(arrayList);
    }

    private List<TerrainSurvey.Found> find(
        ServerLevel serverLevel, BlockPos blockPos, int i, int j, Predicate<TerrainSurvey.Found> predicate, Predicate<TerrainSurvey.Found> predicate1
    ) {
        if (i >= 1 && j >= 1) {
            int k = Math.min(i, 256);
            int l = Math.min(j, 32);
            long m = serverLevel.m_46467_();
            ArrayList arrayList = new ArrayList();
            this.known
                .forEach(
                    (key, found1) -> {
                        long r = (long)found1.point.m_123341_() - blockPos.m_123341_();
                        long s = (long)found1.point.m_123343_() - blockPos.m_123343_();
                        if (key.dimension.equals(serverLevel.m_46472_())
                            && m >= found1.refreshed
                            && m - found1.refreshed <= 12000L
                            && Math.abs(r) <= k
                            && Math.abs(s) <= k
                            && r * r + s * s <= (long)k * k
                            && predicate.test(found1)) {
                            arrayList.add(found1);
                        }
                    }
                );
            Collections.shuffle(arrayList, this.random);
            ArrayList arrayList1 = new ArrayList();
            int n = Math.min(96, arrayList.size());

            for (int o = 0; o < n && arrayList1.size() < l; o++) {
                TerrainSurvey.Found found = (TerrainSurvey.Found)arrayList.get(o);
                if (predicate1.test(found)) {
                    arrayList1.add(found);
                }
            }

            return List.copyOf(arrayList1);
        } else {
            return List.of();
        }
    }

    private static LevelChunk loaded(ServerLevel serverLevel, BlockPos blockPos) {
        return serverLevel.m_7726_().m_7131_(blockPos.m_123341_() >> 4, blockPos.m_123343_() >> 4);
    }

    private static BlockPos surface(ServerLevel serverLevel, int i, int j) {
        BlockPos blockPos = new BlockPos(i, serverLevel.m_141937_(), j);
        LevelChunk levelChunk = loaded(serverLevel, blockPos);
        if (levelChunk != null && levelChunk.m_187658_(Types.MOTION_BLOCKING)) {
            int k = levelChunk.m_5885_(Types.MOTION_BLOCKING, i & 15, j & 15) + 1;
            return k > serverLevel.m_141937_() && k + 2 < serverLevel.m_151558_() ? blockPos.m_175288_(k) : null;
        } else {
            return null;
        }
    }

    private static boolean loadedSurface(ServerLevel serverLevel, BlockPos blockPos) {
        return blockPos.equals(surface(serverLevel, blockPos.m_123341_(), blockPos.m_123343_()));
    }

    private static BlockState state(ServerLevel serverLevel, BlockPos blockPos) {
        LevelChunk levelChunk = loaded(serverLevel, blockPos);
        return levelChunk == null ? null : levelChunk.m_8055_(blockPos);
    }

    private static boolean stand(ServerLevel serverLevel, BlockPos blockPos) {
        return serverLevel.m_6857_().m_61937_(blockPos)
            && support(state(serverLevel, blockPos.m_7495_()), blockPos.m_7495_())
            && air(state(serverLevel, blockPos))
            && air(state(serverLevel, blockPos.m_7494_()));
    }

    private static boolean support(BlockState blockState, BlockPos blockPos) {
        if (blockState != null && blockState.m_60819_().m_76178_()) {
            ResourceLocation resourceLocation = ForgeRegistries.BLOCKS.getKey(blockState.m_60734_());
            String string = resourceLocation == null ? "" : resourceLocation.m_135815_();
            return !string.contains("magma")
                    && !string.contains("cactus")
                    && !string.contains("campfire")
                    && !string.contains("berry")
                    && !string.contains("powder_snow")
                ? blockState.m_60783_(EmptyBlockGetter.INSTANCE, blockPos, Direction.UP)
                : false;
        } else {
            return false;
        }
    }

    private static boolean air(BlockState blockState) {
        return blockState != null && blockState.m_60795_() && blockState.m_60819_().m_76178_();
    }

    private static boolean paving(BlockState blockState) {
        if (blockState == null) {
            return false;
        } else {
            ResourceLocation resourceLocation = ForgeRegistries.BLOCKS.getKey(blockState.m_60734_());
            String string = resourceLocation == null ? "" : resourceLocation.m_135815_();
            return string.contains("asphalt")
                || string.contains("road")
                || string.contains("tarmac")
                || string.endsWith("_concrete")
                || string.equals("smooth_stone")
                || string.contains("pavement");
        }
    }

    private static boolean apron(ServerLevel serverLevel, BlockPos blockPos, Direction direction) {
        Direction direction1 = direction.m_122427_();
        int i = 0;

        for (int j = -2; j <= 5; j++) {
            for (int k = -2; k <= 2; k++) {
                BlockPos blockPos1 = blockPos.m_5484_(direction, j).m_5484_(direction1, k);
                if (!stand(serverLevel, blockPos1) || !air(state(serverLevel, blockPos1.m_6630_(2)))) {
                    return false;
                }

                if (paving(state(serverLevel, blockPos1.m_7495_()))) {
                    i++;
                }
            }
        }

        return i >= 22;
    }

    private static boolean sideAccess(ServerLevel serverLevel, BlockPos blockPos) {
        for (Direction direction : SIDES) {
            if (stand(serverLevel, blockPos.m_121945_(direction))) {
                return true;
            }
        }

        return false;
    }

    private static boolean edge(ServerLevel serverLevel, BlockPos blockPos) {
        for (Direction direction : SIDES) {
            BlockPos blockPos1 = blockPos.m_5484_(direction, 2);
            if (support(state(serverLevel, blockPos1), blockPos1) && support(state(serverLevel, blockPos1.m_7494_()), blockPos1.m_7494_())) {
                return true;
            }
        }

        return false;
    }

    public record Candidate(TerrainSurvey.Kind kind, BlockPos point, Direction exit) {
    }

    private record Found(BlockPos point, Direction exit, TerrainSurvey.Kind kind, boolean outdoor, long refreshed) {
    }

    private record Heading(BlockPos last, int x, int z, long movedAt) {
    }

    private record Key(ResourceKey<Level> dimension, BlockPos point) {
    }

    public static enum Kind {
        ROAD,
        WORKSHOP,
        SERVICE,
        DEPOT,
        POI;
    }
}
