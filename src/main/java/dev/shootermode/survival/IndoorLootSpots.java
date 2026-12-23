package dev.shootermode.survival;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.Heightmap.Types;
import net.minecraftforge.registries.ForgeRegistries;

final class IndoorLootSpots {
    private static final Direction[] SIDES = new Direction[]{Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
    private static final int HALL_RADIUS = 18;
    private static final int SEARCH_BUDGET = 240;
    private static final int DOOR_SECTIONS = 8;
    private static final int DOOR_LIMIT = 18;
    private static final IndoorLootSpots.Cell UNKNOWN = new IndoorLootSpots.Cell(false, false, false, false, false, false);

    private IndoorLootSpots() {
    }

    static boolean isIndoor(ServerLevel serverLevel, BlockPos blockPos) {
        return blockPos.m_123342_() > serverLevel.m_141937_() && blockPos.m_123342_() + 7 < serverLevel.m_151558_() && serverLevel.m_6857_().m_61937_(blockPos)
            ? isIndoor(liveView(serverLevel), blockPos)
            : false;
    }

    /** A screened candidate may still stand on the actual ceiling of a building.
     * Confirm the same supporting block is the first roof of a reachable indoor
     * room directly below. Only loaded geometry is inspected; natural platforms
     * and sturdy ground are not rejected merely because of their material.
     */
    static boolean isBuildingRoof(ServerLevel serverLevel, BlockPos candidate) {
        BlockPos support = candidate.m_7495_();
        IndoorLootSpots.View view = liveView(serverLevel);
        if (!view.cell(support).roofCover) {
            return false;
        }
        // Match the existing indoor ceiling-height bounds, not a new heuristic.
        for (int height = 2; height <= 8; height++) {
            BlockPos feet = support.m_6625_(height);
            if (clearFloor(view, feet) && roof(view, feet) == height && isIndoor(view, feet)) {
                return true;
            }
        }
        return false;
    }

    static boolean isIndoorWithBarrel(ServerLevel serverLevel, final BlockPos blockPos) {
        if (blockPos.m_123342_() > serverLevel.m_141937_() && blockPos.m_123342_() + 7 < serverLevel.m_151558_() && serverLevel.m_6857_().m_61937_(blockPos)) {
            final IndoorLootSpots.View view = liveView(serverLevel);
            return isIndoor(new IndoorLootSpots.View() {
                @Override
                public IndoorLootSpots.Cell cell(BlockPos blockPos1) {
                    return blockPos1.equals(blockPos) ? new IndoorLootSpots.Cell(true, false, false, false, false, true) : view.cell(blockPos1);
                }

                @Override
                public boolean skyOpen(BlockPos blockPos1) {
                    return view.skyOpen(blockPos1);
                }
            }, blockPos);
        } else {
            return false;
        }
    }

    static boolean isIndoor(IndoorLootSpots.View view, BlockPos blockPos) {
        if (!clearFloor(view, blockPos)) {
            return false;
        } else {
            int i = roof(view, blockPos);
            if (i < 2) {
                return false;
            } else {
                int j = 1;
                int k = view.cell(blockPos.m_6630_(i)).built ? 1 : 0;

                for (Direction direction : SIDES) {
                    BlockPos blockPos1 = blockPos.m_121945_(direction);
                    int l = roof(view, blockPos1);
                    if (l >= 2 && Math.abs(l - i) <= 2) {
                        j++;
                        if (view.cell(blockPos1.m_6630_(l)).built) {
                            k++;
                        }
                    }
                }

                if (j < 4) {
                    return false;
                } else {
                    int n = 0;
                    int o = 0;

                    for (Direction direction1 : SIDES) {
                        for (int m = 1; m <= 7; m++) {
                            BlockPos blockPos2 = blockPos.m_5484_(direction1, m);
                            IndoorLootSpots.Cell cell = view.cell(blockPos2);
                            IndoorLootSpots.Cell cell1 = view.cell(blockPos2.m_7494_());
                            if (!cell.known || !cell1.known) {
                                break;
                            }

                            if ((cell.solid && cell1.solid || cell.door && cell1.door)
                                && (
                                    solidWall(view, blockPos2.m_121945_(direction1.m_122427_()))
                                        || solidWall(view, blockPos2.m_121945_(direction1.m_122428_()))
                                )) {
                                n++;
                                if (cell.built || cell1.built || cell.door) {
                                    o++;
                                }
                                break;
                            }

                            if (roof(view, blockPos2) < 0) {
                                break;
                            }
                        }
                    }

                    return n >= 3 && (o >= 2 || o >= 1 && k >= 2) ? outsideReachable(view, blockPos) : false;
                }
            }
        }
    }

    private static boolean outsideReachable(IndoorLootSpots.View view, BlockPos blockPos) {
        ArrayDeque arrayDeque = new ArrayDeque();
        HashSet hashSet = new HashSet();
        hashSet.add(blockPos);

        for (Direction direction : SIDES) {
            BlockPos blockPos1 = blockPos.m_121945_(direction);
            if (clearFloor(view, blockPos1) && roof(view, blockPos1) > 0 && hashSet.add(blockPos1)) {
                arrayDeque.add(blockPos1);
            }
        }

        for (int j = 0; !arrayDeque.isEmpty() && j < 240; j++) {
            BlockPos blockPos4 = (BlockPos)arrayDeque.removeFirst();

            for (Direction direction1 : SIDES) {
                BlockPos blockPos2 = blockPos4.m_121945_(direction1);
                if (Math.abs(blockPos2.m_123341_() - blockPos.m_123341_()) + Math.abs(blockPos2.m_123343_() - blockPos.m_123343_()) <= 18) {
                    BlockPos blockPos3 = nextStep(view, blockPos4, blockPos2);
                    if (blockPos3 != null && Math.abs(blockPos3.m_123342_() - blockPos.m_123342_()) <= 4 && hashSet.add(blockPos3)) {
                        int i = roof(view, blockPos3);
                        if (i == -1 && clearFloor(view, blockPos3) && view.skyOpen(blockPos3)) {
                            return true;
                        }

                        if (i >= 2 || i == -1) {
                            arrayDeque.addLast(blockPos3);
                        }
                    }
                }
            }
        }

        return false;
    }

    private static BlockPos nextStep(IndoorLootSpots.View view, BlockPos blockPos, BlockPos blockPos1) {
        if (passable(view, blockPos1)) {
            return blockPos1;
        } else if (view.cell(blockPos.m_6630_(2)).air && passable(view, blockPos1.m_7494_())) {
            return blockPos1.m_7494_();
        } else {
            return view.cell(blockPos1.m_7494_()).air && passable(view, blockPos1.m_7495_()) ? blockPos1.m_7495_() : null;
        }
    }

    private static boolean solidWall(IndoorLootSpots.View view, BlockPos blockPos) {
        return view.cell(blockPos).solid && view.cell(blockPos.m_7494_()).solid;
    }

    private static boolean passable(IndoorLootSpots.View view, BlockPos blockPos) {
        IndoorLootSpots.Cell cell = view.cell(blockPos);
        IndoorLootSpots.Cell cell1 = view.cell(blockPos.m_7494_());
        IndoorLootSpots.Cell cell2 = view.cell(blockPos.m_7495_());
        boolean bl = cell2.sturdy || cell2.routeStep && view.cell(blockPos.m_6625_(2)).sturdy;
        return bl && (cell.air && cell1.air || cell.door && cell1.door);
    }

    private static boolean clearFloor(IndoorLootSpots.View view, BlockPos blockPos) {
        return view.cell(blockPos).air && view.cell(blockPos.m_7494_()).air && view.cell(blockPos.m_7495_()).sturdy;
    }

    private static int roof(IndoorLootSpots.View view, BlockPos blockPos) {
        for (int i = 2; i <= 8; i++) {
            IndoorLootSpots.Cell cell = view.cell(blockPos.m_6630_(i));
            if (!cell.known) {
                return -2;
            }

            if (cell.roofCover) {
                return i;
            }

            if (!cell.air && !cell.nonObstructingLight) {
                return -2;
            }
        }

        return -1;
    }

    static List<BlockPos> near(ServerLevel serverLevel, BlockPos blockPos, int i, int j, int k) {
        int l = Math.min(56, j);
        int m = Math.max(0, i);
        if (l > 0 && m <= l && k > 0) {
            int n = Math.min(12, k);
            LinkedHashSet linkedHashSet = new LinkedHashSet();
            int o = Math.max(4, (l * 2 + 11) / 12);
            int p = (l * 2 + o) / o;
            int q = p * p;
            int r = serverLevel.f_46441_.m_188503_(q);
            int s = serverLevel.f_46441_.m_188503_(o);
            int t = serverLevel.f_46441_.m_188503_(o);
            IndoorLootSpots.View view = liveView(serverLevel);

            for (IndoorLootSpots.DoorHint doorHint : doorHints(serverLevel, blockPos, l)) {
                for (BlockPos blockPos1 : doorNeighborhood(doorHint.feet, doorHint.facing)) {
                    if (ExplorationCadence.inBand(blockPos1.m_123341_(), blockPos1.m_123343_(), blockPos.m_123341_(), blockPos.m_123343_(), m, l)
                        && !linkedHashSet.contains(blockPos1)
                        && isIndoor(view, blockPos1)) {
                        linkedHashSet.add(blockPos1);
                        break;
                    }
                }

                if (linkedHashSet.size() == n) {
                    return List.copyOf(linkedHashSet);
                }
            }

            for (int y = 0; y < q && linkedHashSet.size() < n; y++) {
                int z = (r + y) % q;
                int ba = z % p * o - l + s;
                int bb = z / p * o - l + t;
                if (ba * ba + bb * bb >= m * m && ba * ba + bb * bb <= l * l) {
                    BlockPos blockPos2 = blockPos.m_7918_(ba, 0, bb);
                    LevelChunk levelChunk = serverLevel.m_7726_().m_7131_(blockPos2.m_123341_() >> 4, blockPos2.m_123343_() >> 4);
                    if (levelChunk != null) {
                        int u = levelChunk.m_187658_(Types.MOTION_BLOCKING)
                            ? levelChunk.m_5885_(Types.MOTION_BLOCKING, blockPos2.m_123341_() & 15, blockPos2.m_123343_() & 15) + 1
                            : blockPos.m_123342_() + 5;
                        int v = Math.max(serverLevel.m_141937_() + 1, blockPos.m_123342_() - 14);
                        int w = Math.min(serverLevel.m_151558_() - 9, Math.min(blockPos.m_123342_() + 14, u - 2));
                        if (serverLevel.m_6857_().m_61937_(blockPos2)) {
                            for (int x : floorOrder(blockPos.m_123342_(), v, w)) {
                                BlockPos blockPos3 = blockPos2.m_175288_(x);
                                if (isIndoor(view, blockPos3)) {
                                    linkedHashSet.add(blockPos3);
                                    break;
                                }
                            }
                        }
                    }
                }
            }

            return List.copyOf(linkedHashSet);
        } else {
            return List.of();
        }
    }

    static List<BlockPos> doorNeighborhood(BlockPos blockPos, Direction direction) {
        if (direction.m_122434_().m_122478_()) {
            return List.of();
        } else {
            ArrayList arrayList = new ArrayList(18);

            for (int i : new int[]{2, 1, 3}) {
                for (Direction direction1 : new Direction[]{direction, direction.m_122424_()}) {
                    BlockPos blockPos1 = blockPos.m_5484_(direction1, i);
                    arrayList.add(blockPos1.m_121945_(direction1.m_122427_()));
                    arrayList.add(blockPos1.m_121945_(direction1.m_122428_()));
                    arrayList.add(blockPos1);
                }
            }

            return arrayList;
        }
    }

    private static List<IndoorLootSpots.DoorHint> doorHints(ServerLevel serverLevel, BlockPos blockPos, int i) {
        ArrayList arrayList = new ArrayList();
        ArrayList<ChunkPos> arrayList1 = new ArrayList<>();
        int j = i + 4;

        for (int k = blockPos.m_123341_() - j >> 4; k <= blockPos.m_123341_() + j >> 4; k++) {
            for (int l = blockPos.m_123343_() - j >> 4; l <= blockPos.m_123343_() + j >> 4; l++) {
                arrayList1.add(new ChunkPos(k, l));
            }
        }

        arrayList1.sort(Comparator.comparingLong(chunkPos1 -> {
            long w = chunkPos1.m_151390_() - blockPos.m_123341_();
            long x = chunkPos1.m_151393_() - blockPos.m_123343_();
            return w * w + x * x;
        }));
        int u = Math.max(serverLevel.m_141937_() + 1, blockPos.m_123342_() - 10);
        int v = Math.min(serverLevel.m_151558_() - 3, blockPos.m_123342_() + 10);
        if (u > v) {
            return List.of();
        } else {
            int m = 0;

            for (ChunkPos chunkPos : arrayList1) {
                LevelChunk levelChunk = serverLevel.m_7726_().m_7131_(chunkPos.f_45578_, chunkPos.f_45579_);
                if (levelChunk != null) {
                    for (int n = u >> 4; n <= v >> 4; n++) {
                        int o = levelChunk.m_151566_(n);
                        if (o >= 0 && o < levelChunk.m_151559_()) {
                            LevelChunkSection levelChunkSection = levelChunk.m_183278_(o);
                            if (levelChunkSection.m_63002_(IndoorLootSpots::lowerDoor)) {
                                if (m++ >= 8) {
                                    return arrayList;
                                }

                                for (int p = Math.max(u, n << 4); p <= Math.min(v, (n << 4) + 15); p++) {
                                    for (int q = 0; q < 16; q++) {
                                        for (int r = 0; r < 16; r++) {
                                            int s = chunkPos.m_45604_() + r;
                                            int t = chunkPos.m_45605_() + q;
                                            if (ExplorationCadence.inBand(s, t, blockPos.m_123341_(), blockPos.m_123343_(), 0, j)) {
                                                BlockState blockState = levelChunkSection.m_62982_(r, p & 15, q);
                                                if (lowerDoor(blockState)) {
                                                    BlockPos blockPos1 = new BlockPos(s, p, t);
                                                    if (serverLevel.m_6857_().m_61937_(blockPos1)) {
                                                        arrayList.add(new IndoorLootSpots.DoorHint(blockPos1, blockState.m_61143_(DoorBlock.f_52726_)));
                                                    }

                                                    if (arrayList.size() >= 18) {
                                                        return arrayList;
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            return arrayList;
        }
    }

    private static boolean lowerDoor(BlockState blockState) {
        return blockState.m_60734_() instanceof DoorBlock && blockState.m_61143_(DoorBlock.f_52730_) == DoubleBlockHalf.LOWER;
    }

    static int[] floorOrder(int i, int j, int k) {
        if (j > k) {
            return new int[0];
        } else {
            int[] l = new int[k - j + 1];
            int m = Math.max(j, Math.min(k, i));
            int n = 0;
            l[n++] = m;

            for (int o = 1; n < l.length; o++) {
                if (m - o >= j) {
                    l[n++] = m - o;
                }

                if (m + o <= k) {
                    l[n++] = m + o;
                }
            }

            return l;
        }
    }

    private static IndoorLootSpots.View liveView(final ServerLevel serverLevel) {
        return new IndoorLootSpots.View() {
            private final Map<BlockPos, IndoorLootSpots.Cell> cells = new HashMap<>();
            private final Map<Long, Integer> columnTops = new HashMap<>();

            @Override
            public IndoorLootSpots.Cell cell(BlockPos blockPos) {
                return this.cells.computeIfAbsent(blockPos, blockPos1 -> IndoorLootSpots.state(serverLevel, blockPos1));
            }

            @Override
            public boolean skyOpen(BlockPos blockPos) {
                long l = (long)blockPos.m_123341_() << 32 | Integer.toUnsignedLong(blockPos.m_123343_());
                int i = this.columnTops
                    .computeIfAbsent(
                        l,
                        long1 -> {
                            LevelChunk levelChunk = serverLevel.m_7726_().m_7131_(blockPos.m_123341_() >> 4, blockPos.m_123343_() >> 4);
                            return levelChunk != null && levelChunk.m_187658_(Types.WORLD_SURFACE)
                                ? levelChunk.m_5885_(Types.WORLD_SURFACE, blockPos.m_123341_() & 15, blockPos.m_123343_() & 15)
                                : Integer.MAX_VALUE;
                        }
                    );
                return i < blockPos.m_123342_();
            }
        };
    }

    private static IndoorLootSpots.Cell state(ServerLevel serverLevel, BlockPos blockPos) {
        if (serverLevel.m_6857_().m_61937_(blockPos) && blockPos.m_123342_() >= serverLevel.m_141937_() && blockPos.m_123342_() < serverLevel.m_151558_()) {
            LevelChunk levelChunk = serverLevel.m_7726_().m_7131_(blockPos.m_123341_() >> 4, blockPos.m_123343_() >> 4);
            if (levelChunk == null) {
                return UNKNOWN;
            } else {
                BlockState blockState = levelChunk.m_8055_(blockPos);
                if (!blockState.m_60819_().m_76178_()) {
                    return new IndoorLootSpots.Cell(false, false, false, false, false, true);
                } else {
                    ResourceLocation resourceLocation = ForgeRegistries.BLOCKS.getKey(blockState.m_60734_());
                    String string = resourceLocation == null ? "" : resourceLocation.m_135815_();
                    boolean bl = blockState.m_60734_() instanceof DoorBlock
                        && (!string.contains("iron") && !string.contains("steel") || blockState.m_61143_(DoorBlock.f_52727_));
                    boolean bl1 = blockState.m_60838_(EmptyBlockGetter.INSTANCE, blockPos);
                    boolean bl2 = string.endsWith("_log") || string.endsWith("_wood") || string.endsWith("_stem");
                    boolean bl3 = (blockState.m_60734_() instanceof StairBlock || blockState.m_60734_() instanceof SlabBlock)
                        && (
                            string.contains("cobblestone")
                                || string.contains("brick")
                                || string.contains("sandstone")
                                || string.contains("spruce")
                                || string.contains("oak")
                                || string.contains("birch")
                                || string.contains("acacia")
                                || string.contains("jungle")
                                || string.contains("mangrove")
                                || string.contains("cherry")
                                || string.contains("crimson")
                                || string.contains("warped")
                                || string.contains("bamboo")
                                || string.startsWith("stone_")
                        );
                    boolean bl4 = bl2
                        || bl3
                        || string.contains("cobblestone")
                        || string.contains("brick")
                        || string.contains("planks")
                        || string.contains("concrete")
                        || string.contains("terracotta")
                        || string.contains("glass")
                        || string.contains("wallpaper")
                        || string.contains("drywall")
                        || string.contains("gypsum")
                        || string.contains("plaster")
                        || string.contains("roof")
                        || string.contains("stucco")
                        || string.contains("metal_panel")
                        || string.contains("tiled_wall")
                        || string.contains("cinder_block")
                        || string.contains("wooden_wall");
                    boolean bl5 = (bl1 || blockState.m_60783_(EmptyBlockGetter.INSTANCE, blockPos, Direction.UP))
                        && !string.contains("magma")
                        && !string.contains("campfire")
                        && !string.contains("powder_snow")
                        && !string.contains("cactus");
                    boolean bl6 = blockState.m_60713_(Blocks.f_50081_)
                        || blockState.m_60713_(Blocks.f_50082_)
                        || blockState.m_60713_(Blocks.f_50139_)
                        || blockState.m_60713_(Blocks.f_50140_)
                        || blockState.m_60713_(Blocks.f_50174_)
                        || blockState.m_60713_(Blocks.f_50123_);
                    boolean bl7 = blockState.m_60734_() instanceof StairBlock && blockState.m_61143_(StairBlock.f_56842_) == Half.BOTTOM
                        || blockState.m_60734_() instanceof SlabBlock && blockState.m_61143_(SlabBlock.f_56353_) == SlabType.BOTTOM;
                    return new IndoorLootSpots.Cell(blockState.m_60795_(), bl1 || string.contains("glass_pane"), bl4, bl, bl5, true, bl1 || bl3, bl6, bl7);
                }
            }
        } else {
            return UNKNOWN;
        }
    }

    record Cell(
        boolean air,
        boolean solid,
        boolean built,
        boolean door,
        boolean sturdy,
        boolean known,
        boolean roofCover,
        boolean nonObstructingLight,
        boolean routeStep
    ) {
        Cell(boolean bl, boolean bl1, boolean bl2, boolean bl3, boolean bl4, boolean bl5) {
            this(bl, bl1, bl2, bl3, bl4, bl5, bl1, false, false);
        }

        Cell(boolean bl, boolean bl1, boolean bl2, boolean bl3, boolean bl4, boolean bl5, boolean bl6) {
            this(bl, bl1, bl2, bl3, bl4, bl5, bl6, false, false);
        }

        Cell(boolean bl, boolean bl1, boolean bl2, boolean bl3, boolean bl4, boolean bl5, boolean bl6, boolean bl7) {
            this(bl, bl1, bl2, bl3, bl4, bl5, bl6, bl7, false);
        }
    }

    private record DoorHint(BlockPos feet, Direction facing) {
    }

    interface View {
        IndoorLootSpots.Cell cell(BlockPos blockPos);

        default boolean skyOpen(BlockPos blockPos) {
            return true;
        }
    }
}
