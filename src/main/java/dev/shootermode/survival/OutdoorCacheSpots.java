package dev.shootermode.survival;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap.Types;

final class OutdoorCacheSpots {
    private static final Direction[] SIDES = new Direction[]{Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
    private static final int GRID = 12;
    private static final int LIMIT = 12;
    private static final int MAX_RADIUS = 88;
    private static final int NATURAL_BUFFER = 160;

    private OutdoorCacheSpots() {
    }

    static boolean sparse(BlockPos blockPos, BlockPos blockPos1) {
        long l = (long)blockPos.m_123341_() - blockPos1.m_123341_();
        long m = (long)blockPos.m_123343_() - blockPos1.m_123343_();
        return l * l + m * m >= 25600L;
    }

    static boolean isOutdoor(ServerLevel serverLevel, BlockPos blockPos) {
        return Level.f_46428_.equals(serverLevel.m_46472_()) && isOutdoor(liveView(serverLevel), blockPos);
    }

    static boolean isOutdoor(OutdoorCacheSpots.View view, BlockPos blockPos) {
        if (clearFloor(view, blockPos) && grounded(view, blockPos)) {
            int i = 0;

            for (Direction direction : SIDES) {
                BlockPos blockPos1 = blockPos.m_121945_(direction);
                BlockPos blockPos2 = blockPos1.m_121945_(direction);
                if (clearFloor(view, blockPos1) && clearFloor(view, blockPos2) && grounded(view, blockPos1) && grounded(view, blockPos2)) {
                    if (++i >= 2) {
                        return true;
                    }
                }
            }

            return false;
        } else {
            return false;
        }
    }

    private static boolean clearFloor(OutdoorCacheSpots.View view, BlockPos blockPos) {
        return view.skyOpen(blockPos)
            && view.at(blockPos) == OutdoorCacheSpots.Cell.AIR
            && view.at(blockPos.m_7494_()) == OutdoorCacheSpots.Cell.AIR
            && solid(view.at(blockPos.m_7495_()));
    }

    private static boolean grounded(OutdoorCacheSpots.View view, BlockPos blockPos) {
        OutdoorCacheSpots.Cell cell = view.at(blockPos.m_7495_());
        if (cell == OutdoorCacheSpots.Cell.NATURAL_GROUND) {
            return true;
        } else if (!solid(cell)) {
            return false;
        } else {
            OutdoorCacheSpots.Cell cell1 = view.at(blockPos.m_6625_(2));
            return cell1 == OutdoorCacheSpots.Cell.NATURAL_GROUND
                ? true
                : solid(cell1) && solid(view.at(blockPos.m_6625_(3))) && solid(view.at(blockPos.m_6625_(4)));
        }
    }

    private static boolean solid(OutdoorCacheSpots.Cell cell) {
        return cell == OutdoorCacheSpots.Cell.NATURAL_GROUND || cell == OutdoorCacheSpots.Cell.SOLID;
    }

    static List<BlockPos> near(ServerLevel serverLevel, BlockPos blockPos, int i, int j, int k) {
        int l = Math.min(88, j);
        int m = Math.max(0, i);
        if (Level.f_46428_.equals(serverLevel.m_46472_()) && l >= 1 && m <= l && k > 0) {
            int n = Math.min(k, 12);
            int o = Math.max(1, (l * 2 + 12 - 1) / 12);
            int p = serverLevel.f_46441_.m_188503_(144);
            ArrayList arrayList = new ArrayList(n);
            OutdoorCacheSpots.View view = liveView(serverLevel);

            for (int q = 0; q < 144 && arrayList.size() < n; q++) {
                int r = (p + q) % 144;
                int s = r % 12 * o - l + serverLevel.f_46441_.m_188503_(o);
                int t = r / 12 * o - l + serverLevel.f_46441_.m_188503_(o);
                if (ExplorationCadence.inBand(s, t, 0, 0, m, l)) {
                    BlockPos blockPos1 = blockPos.m_7918_(s, 0, t);
                    int u = top(serverLevel, blockPos1);
                    if (u != Integer.MAX_VALUE) {
                        BlockPos blockPos2 = blockPos1.m_175288_(u + 1);
                        if (Math.abs(blockPos2.m_123342_() - blockPos.m_123342_()) <= 10 && isOutdoor(view, blockPos2)) {
                            arrayList.add(blockPos2);
                        }
                    }
                }
            }

            return List.copyOf(arrayList);
        } else {
            return List.of();
        }
    }

    private static OutdoorCacheSpots.View liveView(final ServerLevel serverLevel) {
        return new OutdoorCacheSpots.View() {
            @Override
            public OutdoorCacheSpots.Cell at(BlockPos blockPos) {
                return OutdoorCacheSpots.state(serverLevel, blockPos);
            }

            @Override
            public boolean skyOpen(BlockPos blockPos) {
                return OutdoorCacheSpots.top(serverLevel, blockPos) < blockPos.m_123342_();
            }
        };
    }

    private static int top(ServerLevel serverLevel, BlockPos blockPos) {
        if (blockPos.m_123342_() >= serverLevel.m_141937_() && blockPos.m_123342_() + 1 < serverLevel.m_151558_() && serverLevel.m_6857_().m_61937_(blockPos)) {
            LevelChunk levelChunk = serverLevel.m_7726_().m_7131_(blockPos.m_123341_() >> 4, blockPos.m_123343_() >> 4);
            return levelChunk != null && levelChunk.m_187658_(Types.WORLD_SURFACE)
                ? levelChunk.m_5885_(Types.WORLD_SURFACE, blockPos.m_123341_() & 15, blockPos.m_123343_() & 15)
                : Integer.MAX_VALUE;
        } else {
            return Integer.MAX_VALUE;
        }
    }

    private static OutdoorCacheSpots.Cell state(ServerLevel serverLevel, BlockPos blockPos) {
        if (!serverLevel.m_151570_(blockPos) && serverLevel.m_6857_().m_61937_(blockPos)) {
            LevelChunk levelChunk = serverLevel.m_7726_().m_7131_(blockPos.m_123341_() >> 4, blockPos.m_123343_() >> 4);
            if (levelChunk == null) {
                return OutdoorCacheSpots.Cell.UNKNOWN;
            } else {
                BlockState blockState = levelChunk.m_8055_(blockPos);
                if (!blockState.m_60819_().m_76178_()) {
                    return OutdoorCacheSpots.Cell.UNSAFE;
                } else if (blockState.m_60795_()) {
                    return OutdoorCacheSpots.Cell.AIR;
                } else if (!blockState.m_60713_(Blocks.f_50450_)
                    && !blockState.m_60713_(Blocks.f_50683_)
                    && !blockState.m_60713_(Blocks.f_50684_)
                    && !blockState.m_60713_(Blocks.f_50128_)
                    && !blockState.m_60713_(Blocks.f_152499_)
                    && blockState.m_60783_(EmptyBlockGetter.INSTANCE, blockPos, Direction.UP)) {
                    return !blockState.m_204336_(BlockTags.f_144274_)
                            && !blockState.m_204336_(BlockTags.f_13029_)
                            && !blockState.m_204336_(BlockTags.f_13061_)
                            && !blockState.m_60713_(Blocks.f_49994_)
                            && !blockState.m_60713_(Blocks.f_50752_)
                            && !blockState.m_60713_(Blocks.f_50129_)
                            && !blockState.m_60713_(Blocks.f_50127_)
                            && !blockState.m_60713_(Blocks.f_220864_)
                            && !blockState.m_60713_(Blocks.f_50195_)
                            && !blockState.m_60713_(Blocks.f_50352_)
                        ? OutdoorCacheSpots.Cell.SOLID
                        : OutdoorCacheSpots.Cell.NATURAL_GROUND;
                } else {
                    return OutdoorCacheSpots.Cell.UNSAFE;
                }
            }
        } else {
            return OutdoorCacheSpots.Cell.UNKNOWN;
        }
    }

    static enum Cell {
        UNKNOWN,
        AIR,
        NATURAL_GROUND,
        SOLID,
        UNSAFE;
    }

    interface View {
        OutdoorCacheSpots.Cell at(BlockPos blockPos);

        boolean skyOpen(BlockPos blockPos);
    }
}
