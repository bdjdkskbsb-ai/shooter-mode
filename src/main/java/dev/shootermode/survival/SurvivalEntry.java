package dev.shootermode.survival;

import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Plane;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap.Types;
import net.minecraft.world.phys.AABB;

final class SurvivalEntry {
    private static final int RADIUS = 500;
    private static final int MAX_SAMPLES = 384;

    private SurvivalEntry() {
    }

    static Optional<BlockPos> choose(ServerLevel serverLevel, ServerPlayer serverPlayer) {
        BlockPos blockPos = serverLevel.m_220360_();

        for (int i = 0; i < 384; i++) {
            int j = i < 192 ? 500 : (i < 320 ? 200 : 80);
            int k = serverLevel.f_46441_.m_188503_(j * 2 + 1) - j;
            int l = serverLevel.f_46441_.m_188503_(j * 2 + 1) - j;
            if (k * k + l * l <= j * j && (k != 0 || l != 0)) {
                BlockPos blockPos1 = blockPos.m_7918_(k, 0, l);
                if (serverLevel.m_46805_(blockPos1)) {
                    BlockPos blockPos2 = serverLevel.m_5452_(Types.MOTION_BLOCKING_NO_LEAVES, blockPos1);
                    if (Math.abs(blockPos2.m_123342_() - blockPos.m_123342_()) <= 28
                        && (serverPlayer.m_9236_() != serverLevel || !(blockPos2.m_203193_(serverPlayer.m_20182_()) < 9.0))
                        && safe(serverLevel, serverPlayer, blockPos2)) {
                        return Optional.of(blockPos2);
                    }
                }
            }
        }

        return Optional.empty();
    }

    static BlockPos nearby(ServerLevel level, ServerPlayer player, BlockPos origin, java.util.Set<BlockPos> used) {
        for (int r=1;r<=4;r++) for (int x=-r;x<=r;x++) for (int z=-r;z<=r;z++) {
            if (Math.max(Math.abs(x),Math.abs(z))!=r) continue;
            BlockPos pos=origin.m_7918_(x,0,z);
            if (!used.contains(pos) && pos.m_203193_(player.m_20182_())>=9 && safe(level,player,pos)) return pos;
        }
        return null;
    }

    static boolean safe(ServerLevel serverLevel, ServerPlayer serverPlayer, BlockPos blockPos) {
        if (!Reentry.accept(serverLevel, serverPlayer, blockPos)) {
            return false;
        } else if (blockPos.m_123342_() > serverLevel.m_141937_()
            && blockPos.m_123342_() + 2 < serverLevel.m_151558_()
            && serverLevel.m_6857_().m_61937_(blockPos)) {
            for (int i = -1; i <= 1; i++) {
                for (int j = -1; j <= 1; j++) {
                    if (!serverLevel.m_46805_(blockPos.m_7918_(i, 0, j))) {
                        return false;
                    }
                }
            }

            if (!standing(serverLevel, blockPos)) {
                return false;
            } else {
                boolean bl = false;

                for (Direction direction : Plane.HORIZONTAL) {
                    BlockPos blockPos1 = blockPos.m_121945_(direction);
                    if (serverLevel.m_6857_().m_61937_(blockPos1) && standing(serverLevel, blockPos1)) {
                        bl = true;
                        break;
                    }
                }

                if (!bl) {
                    return false;
                } else {
                    AABB aABB = new AABB(
                        blockPos.m_123341_() + 0.16,
                        blockPos.m_123342_(),
                        blockPos.m_123343_() + 0.16,
                        blockPos.m_123341_() + 0.84,
                        blockPos.m_123342_() + 1.9,
                        blockPos.m_123343_() + 0.84
                    );
                    return serverLevel.m_45756_(serverPlayer, aABB);
                }
            }
        } else {
            return false;
        }
    }

    static boolean standing(ServerLevel serverLevel, BlockPos blockPos) {
        BlockPos blockPos1 = blockPos.m_7495_();
        BlockState blockState = serverLevel.m_8055_(blockPos1);
        BlockState blockState1 = serverLevel.m_8055_(blockPos);
        BlockState blockState2 = serverLevel.m_8055_(blockPos.m_7494_());
        return blockState.m_60783_(serverLevel, blockPos1, Direction.UP)
            && !blockState.m_204336_(BlockTags.f_13035_)
            && !danger(blockState)
            && !danger(blockState1)
            && !danger(blockState2)
            && blockState.m_60819_().m_76178_()
            && blockState1.m_60819_().m_76178_()
            && blockState2.m_60819_().m_76178_()
            && blockState1.m_60812_(serverLevel, blockPos).m_83281_()
            && blockState2.m_60812_(serverLevel, blockPos.m_7494_()).m_83281_();
    }

    static boolean danger(BlockState blockState) {
        return blockState.m_60713_(Blocks.f_50450_)
            || blockState.m_60713_(Blocks.f_50128_)
            || blockState.m_60713_(Blocks.f_50683_)
            || blockState.m_60713_(Blocks.f_50684_)
            || blockState.m_60713_(Blocks.f_152499_)
            || blockState.m_60713_(Blocks.f_50685_)
            || blockState.m_60713_(Blocks.f_50070_)
            || blockState.m_204336_(BlockTags.f_13076_)
            || blockState.m_60713_(Blocks.f_152588_);
    }
}
