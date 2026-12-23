package dev.shootermode.survival;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap.Types;

public final class HousingCacheSpots {
    private static final Direction[] SIDES = new Direction[]{Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
    private static final int MAX_RANGE = 88;

    private HousingCacheSpots() {
    }

    static boolean isSafe(ServerLevel serverLevel, BlockPos blockPos) {
        return Level.f_46428_.equals(serverLevel.m_46472_()) && (IndoorLootSpots.isIndoor(serverLevel, blockPos) || isConcealed(serverLevel, blockPos));
    }

    static boolean isConcealed(ServerLevel serverLevel, BlockPos blockPos) {
        return Level.f_46428_.equals(serverLevel.m_46472_()) && newScreened(serverLevel, view(serverLevel), blockPos);
    }

    public static boolean isCoveredStock(ServerLevel serverLevel, BlockPos blockPos) {
        if (!Level.f_46428_.equals(serverLevel.m_46472_())) {
            return false;
        } else {
            BlockState blockState = loadedState(serverLevel, blockPos);
            return blockState != null
                && blockState.m_60713_(Blocks.f_50618_)
                && (IndoorLootSpots.isIndoorWithBarrel(serverLevel, blockPos) || screened(view(serverLevel, blockPos), blockPos));
        }
    }

    static HousingCacheSpots.Kind kind(ServerLevel serverLevel, BlockPos blockPos) {
        if (!Level.f_46428_.equals(serverLevel.m_46472_())) {
            return HousingCacheSpots.Kind.UNSAFE;
        } else if (!IndoorLootSpots.isIndoor(serverLevel, blockPos)) {
            return isConcealed(serverLevel, blockPos) ? HousingCacheSpots.Kind.FOLIAGE : HousingCacheSpots.Kind.UNSAFE;
        } else {
            HousingCacheSpots.View view = view(serverLevel);
            if (!roomBed(view, blockPos)) {
                return HousingCacheSpots.Kind.SHELTER;
            } else {
                for (int i : new int[]{3, 4, 5, 6, -3, -4, -5, -6}) {
                    BlockPos blockPos1 = blockPos.m_6630_(i);
                    if (similarRooms(view, blockPos, blockPos1) && roomBed(view, blockPos1) && IndoorLootSpots.isIndoor(serverLevel, blockPos1)) {
                        return HousingCacheSpots.Kind.APARTMENT;
                    }
                }

                return HousingCacheSpots.Kind.HOME;
            }
        }
    }

    static boolean similarRooms(HousingCacheSpots.View view, BlockPos blockPos, BlockPos blockPos1) {
        if (walk(view, blockPos) && walk(view, blockPos1)) {
            int i = 0;
            int j = 0;

            for (int k = -2; k <= 2; k++) {
                for (int l = -2; l <= 2; l++) {
                    if (Math.abs(k) + Math.abs(l) <= 2) {
                        boolean bl = walk(view, blockPos.m_7918_(k, 0, l));
                        boolean bl1 = walk(view, blockPos1.m_7918_(k, 0, l));
                        if (bl && bl1) {
                            i++;
                        } else if (bl != bl1) {
                            if (++j > 3) {
                                return false;
                            }
                        }
                    }
                }
            }

            return i >= 4;
        } else {
            return false;
        }
    }

    static boolean roomBed(HousingCacheSpots.View view, BlockPos blockPos) {
        if (!walk(view, blockPos)) {
            return false;
        } else {
            HashSet hashSet = new HashSet();
            ArrayDeque arrayDeque = new ArrayDeque();
            hashSet.add(blockPos);
            arrayDeque.add(blockPos);

            for (int i = 0; i < 36 && !arrayDeque.isEmpty(); i++) {
                BlockPos blockPos1 = (BlockPos)arrayDeque.removeFirst();

                for (Direction direction : SIDES) {
                    BlockPos blockPos2 = blockPos1.m_121945_(direction);
                    if (Math.abs(blockPos2.m_123341_() - blockPos.m_123341_()) + Math.abs(blockPos2.m_123343_() - blockPos.m_123343_()) <= 6) {
                        if (view.bed(blockPos2) && view.floor(blockPos2.m_7495_())) {
                            return true;
                        }

                        if (walk(view, blockPos2) && !threshold(view, blockPos2, direction) && hashSet.add(blockPos2)) {
                            arrayDeque.addLast(blockPos2);
                        }
                    }
                }
            }

            return false;
        }
    }

    private static boolean threshold(HousingCacheSpots.View view, BlockPos blockPos, Direction direction) {
        Direction direction1 = direction.m_122427_();
        return !view.clear(blockPos.m_121945_(direction1)) && !view.clear(blockPos.m_121945_(direction1.m_122424_()));
    }

    /** New candidate only; legacy covered stock retains the original check. */
    private static boolean newScreened(ServerLevel level, HousingCacheSpots.View view, BlockPos pos) {
        return screened(view, pos) && !IndoorLootSpots.isBuildingRoof(level, pos);
    }

    static boolean screened(HousingCacheSpots.View view, BlockPos blockPos) {
        if (!walk(view, blockPos)) {
            return false;
        } else {
            int i = 0;
            int j = 0;

            for (Direction direction : SIDES) {
                BlockPos blockPos1 = blockPos.m_121945_(direction);
                BlockPos blockPos2 = blockPos1.m_121945_(direction);
                if (view.leaf(blockPos1)
                    || view.leaf(blockPos1.m_7494_())
                    || view.clear(blockPos1) && view.leaf(blockPos2)
                    || view.clear(blockPos1.m_7494_()) && view.leaf(blockPos2.m_7494_())) {
                    i++;
                }

                if (walk(view, blockPos1) && walk(view, blockPos2)) {
                    j++;
                }
            }

            boolean bl = view.leaf(blockPos.m_6630_(2)) || view.leaf(blockPos.m_6630_(3));
            return j >= 1 && (i >= 3 || bl && i >= 2);
        }
    }

    private static boolean walk(HousingCacheSpots.View view, BlockPos blockPos) {
        return view.clear(blockPos) && view.clear(blockPos.m_7494_()) && view.floor(blockPos.m_7495_());
    }

    static boolean spaced(BlockPos blockPos, BlockPos blockPos1, HousingCacheSpots.Kind kind) {
        long l = (long)blockPos.m_123341_() - blockPos1.m_123341_();
        long m = (long)blockPos.m_123343_() - blockPos1.m_123343_();
        return l * l + m * m >= 1764L || kind == HousingCacheSpots.Kind.APARTMENT && Math.abs((long)blockPos.m_123342_() - blockPos1.m_123342_()) >= 11L;
    }

    static boolean sameStack(BlockPos blockPos, BlockPos blockPos1) {
        long l = (long)blockPos.m_123341_() - blockPos1.m_123341_();
        long m = (long)blockPos.m_123343_() - blockPos1.m_123343_();
        return l * l + m * m <= 225L;
    }

    static List<BlockPos> near(ServerLevel serverLevel, BlockPos blockPos, int i, int j, int k) {
        if (Level.f_46428_.equals(serverLevel.m_46472_()) && k > 0) {
            int l = Math.min(20, k);
            int m = Math.min(88, j);
            int n = Math.max(0, i);
            if (n <= m && m >= 1) {
                LinkedHashSet linkedHashSet = new LinkedHashSet<>(IndoorLootSpots.near(serverLevel, blockPos, n, m, l));

                for (BlockPos blockPos1 : foliage(serverLevel, blockPos, n, m, l - linkedHashSet.size())) {
                    linkedHashSet.add(blockPos1);
                }

                return List.copyOf(linkedHashSet);
            } else {
                return List.of();
            }
        } else {
            return List.of();
        }
    }

    static List<BlockPos> foliage(ServerLevel serverLevel, BlockPos blockPos, int i, int j, int k) {
        if (k > 0 && Level.f_46428_.equals(serverLevel.m_46472_())) {
            ArrayList arrayList = new ArrayList();
            HousingCacheSpots.View view = view(serverLevel);
            int l = Math.max(1, (j * 2 + 11) / 12);
            int m = serverLevel.f_46441_.m_188503_(144);

            for (int n = 0; n < 144 && arrayList.size() < Math.min(14, k); n++) {
                int o = (m + n) % 144;
                int p = o % 12 * l - j + serverLevel.f_46441_.m_188503_(l);
                int q = o / 12 * l - j + serverLevel.f_46441_.m_188503_(l);
                if (ExplorationCadence.inBand(p, q, 0, 0, i, j)) {
                    BlockPos blockPos1 = blockPos.m_7918_(p, 0, q);
                    LevelChunk levelChunk = serverLevel.m_7726_().m_7131_(blockPos1.m_123341_() >> 4, blockPos1.m_123343_() >> 4);
                    if (levelChunk != null && levelChunk.m_187658_(Types.WORLD_SURFACE)) {
                        int r = levelChunk.m_5885_(Types.WORLD_SURFACE, blockPos1.m_123341_() & 15, blockPos1.m_123343_() & 15) + 1;

                        for (int s = 0; s <= 9; s++) {
                            BlockPos blockPos2 = blockPos1.m_175288_(r - s);
                            if (Math.abs(blockPos2.m_123342_() - blockPos.m_123342_()) <= 11 && newScreened(serverLevel, view, blockPos2)) {
                                arrayList.add(blockPos2);
                                break;
                            }
                        }
                    }
                }
            }

            return List.copyOf(arrayList);
        } else {
            return List.of();
        }
    }

    private static HousingCacheSpots.View view(ServerLevel serverLevel) {
        return view(serverLevel, null);
    }

    private static HousingCacheSpots.View view(ServerLevel serverLevel, final BlockPos blockPos) {
        HashMap<BlockPos, Optional<BlockState>> hashMap = new HashMap<>();
        final Function<BlockPos, BlockState> function = blockPos1 -> hashMap.computeIfAbsent(blockPos1, blockPos2 -> Optional.ofNullable(loadedState(serverLevel, blockPos2)))
            .orElse(null);
        return new HousingCacheSpots.View() {
            @Override
            public boolean clear(BlockPos blockPos1) {
                if (blockPos1.equals(blockPos)) {
                    return true;
                } else {
                    BlockState blockState = (BlockState)function.apply(blockPos1);
                    return blockState != null && blockState.m_60795_();
                }
            }

            @Override
            public boolean floor(BlockPos blockPos1) {
                BlockState blockState = (BlockState)function.apply(blockPos1);
                return blockState != null
                    && blockState.m_60819_().m_76178_()
                    && !blockState.m_60713_(Blocks.f_50450_)
                    && !blockState.m_60713_(Blocks.f_50683_)
                    && !blockState.m_60713_(Blocks.f_50684_)
                    && !blockState.m_60713_(Blocks.f_152499_)
                    && !blockState.m_60713_(Blocks.f_50128_)
                    && (
                        blockState.m_204336_(BlockTags.f_13035_) && blockState.m_60838_(EmptyBlockGetter.INSTANCE, blockPos1)
                            || blockState.m_60783_(EmptyBlockGetter.INSTANCE, blockPos1, Direction.UP)
                    );
            }

            @Override
            public boolean leaf(BlockPos blockPos1) {
                BlockState blockState = (BlockState)function.apply(blockPos1);
                return blockState != null && blockState.m_60819_().m_76178_() && blockState.m_204336_(BlockTags.f_13035_);
            }

            @Override
            public boolean bed(BlockPos blockPos1) {
                BlockState blockState = (BlockState)function.apply(blockPos1);
                return blockState != null && blockState.m_60734_() instanceof BedBlock;
            }
        };
    }

    private static BlockState loadedState(ServerLevel serverLevel, BlockPos blockPos) {
        if (!serverLevel.m_151570_(blockPos) && serverLevel.m_6857_().m_61937_(blockPos)) {
            LevelChunk levelChunk = serverLevel.m_7726_().m_7131_(blockPos.m_123341_() >> 4, blockPos.m_123343_() >> 4);
            return levelChunk == null ? null : levelChunk.m_8055_(blockPos);
        } else {
            return null;
        }
    }

    static enum Kind {
        UNSAFE,
        SHELTER,
        HOME,
        APARTMENT,
        FOLIAGE;
    }

    interface View {
        boolean clear(BlockPos blockPos);

        boolean floor(BlockPos blockPos);

        boolean leaf(BlockPos blockPos);

        boolean bed(BlockPos blockPos);
    }
}
