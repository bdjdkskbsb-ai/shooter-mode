package dev.shootermode.survival.npc;

import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Path;

final class SurvivorRoute extends Goal {
    private static final String POINT = "shootermode_route_point";
    private static final String RETURN = "shootermode_route_return";
    private static final String WAIT = "shootermode_route_wait";
    private static final int[][] OFFSETS = new int[][]{{10, 0}, {0, 10}, {-10, 0}, {0, -10}, {7, 7}, {-7, 7}, {-7, -7}, {7, -7}};
    private static final int[] HEIGHTS = new int[]{0, 1, -1};
    private final SurvivorNpc npc;
    private long nextAttempt;
    private BlockPos target;

    SurvivorRoute(SurvivorNpc survivorNpc) {
        this.npc = survivorNpc;
        this.m_7021_(EnumSet.of(Flag.MOVE));
    }

    @Override
    public boolean m_8036_() {
        if (this.npc.routeIdle() && this.npc.m_9236_() instanceof ServerLevel serverLevel) {
            long m = serverLevel.m_46467_();
            CompoundTag compoundTag = this.npc.getPersistentData();
            if (m >= this.nextAttempt && m >= compoundTag.m_128454_("shootermode_route_wait")) {
                this.nextAttempt = m + 60L;
                BlockPos blockPos = this.npc.routeHome();
                boolean bl = compoundTag.m_128471_("shootermode_route_return");
                this.target = bl
                    ? blockPos
                    : (compoundTag.m_128425_("shootermode_route_point", 4) ? BlockPos.m_122022_(compoundTag.m_128454_("shootermode_route_point")) : null);
                if (this.target != null && (!withinHome(blockPos, this.target) || !this.npc.m_21444_(this.target))) {
                    if (!bl) {
                        compoundTag.m_128473_("shootermode_route_point");
                    }

                    this.target = null;
                }

                if (this.target == null && !bl) {
                    int i = this.npc.m_217043_().m_188503_(OFFSETS.length);

                    for (int j = 0; j < OFFSETS.length && this.target == null; j++) {
                        int[] k = OFFSETS[(i + j) % OFFSETS.length];

                        for (int l : HEIGHTS) {
                            BlockPos blockPos1 = blockPos.m_7918_(k[0], l, k[1]);
                            if (stand(serverLevel, blockPos1)) {
                                this.target = blockPos1;
                                break;
                            }
                        }
                    }

                    if (this.target != null) {
                        compoundTag.m_128356_("shootermode_route_point", this.target.m_121878_());
                    }
                }

                if (this.target == null || !serverLevel.m_46805_(this.target)) {
                    return false;
                } else if (!stand(serverLevel, this.target)) {
                    if (!bl) {
                        compoundTag.m_128473_("shootermode_route_point");
                    }

                    return false;
                } else if (this.arrived()) {
                    step(compoundTag, m);
                    return false;
                } else {
                    Path path = this.npc.m_21573_().m_7864_(this.target, 1);
                    if (path != null && path.m_77403_()) {
                        for (int n = 0; n < path.m_77398_(); n++) {
                            if (!serverLevel.m_46805_(path.m_77375_(n).m_77288_())) {
                                return false;
                            }
                        }

                        return this.npc.m_21573_().m_26536_(path, 0.82);
                    } else {
                        if (!bl) {
                            compoundTag.m_128473_("shootermode_route_point");
                        }

                        return false;
                    }
                }
            } else {
                return false;
            }
        } else {
            return false;
        }
    }

    @Override
    public boolean m_8045_() {
        return this.npc.routeIdle() && this.target != null && !this.arrived() && !this.npc.m_21573_().m_26571_() && this.npc.m_9236_().m_46805_(this.target);
    }

    @Override
    public void m_8041_() {
        if (this.npc.routeIdle() && this.target != null && this.arrived()) {
            step(this.npc.getPersistentData(), this.npc.m_9236_().m_46467_());
        }

        this.npc.m_21573_().m_26573_();
        this.target = null;
    }

    private boolean arrived() {
        return this.npc.m_20275_(this.target.m_123341_() + 0.5, this.target.m_123342_(), this.target.m_123343_() + 0.5) <= 4.0;
    }

    static boolean withinHome(BlockPos blockPos, BlockPos blockPos1) {
        return blockPos.m_123331_(blockPos1) <= 144.0;
    }

    static void step(CompoundTag compoundTag, long l) {
        if (compoundTag.m_128471_("shootermode_route_return")) {
            compoundTag.m_128473_("shootermode_route_point");
            compoundTag.m_128473_("shootermode_route_return");
            compoundTag.m_128356_("shootermode_route_wait", l + 240L);
        } else {
            compoundTag.m_128379_("shootermode_route_return", true);
            compoundTag.m_128356_("shootermode_route_wait", l + 100L);
        }
    }

    private static boolean stand(ServerLevel serverLevel, BlockPos blockPos) {
        if (serverLevel.m_46805_(blockPos)
            && serverLevel.m_143340_(blockPos)
            && serverLevel.m_6857_().m_61937_(blockPos)
            && blockPos.m_123342_() > serverLevel.m_141937_()
            && blockPos.m_123342_() < serverLevel.m_151558_() - 1) {
            BlockState blockState = serverLevel.m_8055_(blockPos.m_7495_());
            return blockState.m_60819_().m_76178_()
                && !blockState.m_204336_(BlockTags.f_13087_)
                && !blockState.m_60713_(Blocks.f_50450_)
                && !blockState.m_60713_(Blocks.f_50128_)
                && !blockState.m_60713_(Blocks.f_152499_)
                && blockState.m_60783_(serverLevel, blockPos.m_7495_(), Direction.UP)
                && serverLevel.m_8055_(blockPos).m_60795_()
                && serverLevel.m_8055_(blockPos.m_7494_()).m_60795_();
        } else {
            return false;
        }
    }
}
