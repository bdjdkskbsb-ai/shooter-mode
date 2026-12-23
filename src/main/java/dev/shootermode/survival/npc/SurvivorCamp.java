package dev.shootermode.survival.npc;

import dev.shootermode.survival.SurvivalEvents;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Plane;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Path;

final class SurvivorCamp extends Goal {
    private static final String RETRY_AFTER = "shootermode_camp_retry_after";
    private static final int ARRIVAL_TICKS = 220;
    private static final int REST_TICKS = 360;
    private static final int[][] RINGS = new int[][]{
        {0, 0},
        {3, 0},
        {-3, 0},
        {0, 3},
        {0, -3},
        {4, 4},
        {-4, 4},
        {4, -4},
        {-4, -4},
        {7, 0},
        {-7, 0},
        {0, 7},
        {0, -7},
        {8, 4},
        {-8, 4},
        {8, -4},
        {-8, -4},
        {4, 8},
        {-4, 8},
        {4, -8},
        {-4, -8},
        {11, 0},
        {-11, 0},
        {0, 11},
        {0, -11}
    };
    private static final int[] HEIGHTS = new int[]{0, -1, 1, -2, 2};
    private static final WeakHashMap<SurvivorNpc, BlockPos> RESTING = new WeakHashMap<>();
    private final SurvivorNpc npc;
    private long nextSearch = -1L;
    private long nextSafetyCheck;
    private long arriveBy;
    private long restUntil;
    private BlockPos target;
    private boolean leaving;
    private Path path;

    SurvivorCamp(SurvivorNpc survivorNpc) {
        this.npc = survivorNpc;
        this.m_7021_(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    static boolean resting(SurvivorNpc survivorNpc) {
        return !survivorNpc.m_9236_().f_46443_ && survivorNpc.routeIdle() && RESTING.containsKey(survivorNpc);
    }

    @Override
    public boolean m_8036_() {
        if (this.npc.routeIdle() && this.npc.agenda().mayCamp() && this.npc.m_9236_() instanceof ServerLevel serverLevel) {
            long l = serverLevel.m_46467_();
            if (this.nextSearch < 0L) {
                this.nextSearch = l + 180L + this.npc.m_217043_().m_188503_(221);
            }

            if (l >= this.nextSearch && l >= this.npc.getPersistentData().m_128454_("shootermode_camp_retry_after")) {
                this.nextSearch = l + 160L + this.npc.m_217043_().m_188503_(121);
                if (this.unsafe(serverLevel, null)) {
                    return false;
                } else {
                    BlockPos blockPos = this.npc.m_20183_();
                    ArrayList<BlockPos> arrayList = new ArrayList<>();
                    if (this.npc.m_21444_(this.npc.routeHome()) && this.npc.routeHome().m_123331_(blockPos) < 121.0) {
                        arrayList.add(this.npc.routeHome());
                    }

                    arrayList.addAll(probes(blockPos));
                    int i = 0;

                    for (BlockPos blockPos1 : arrayList) {
                        if (this.npc.m_21444_(blockPos1) && shelter(serverLevel, blockPos1) && !unsafeAt(serverLevel, blockPos1)) {
                            if (this.closeToCenter(blockPos1)) {
                                this.target = blockPos1;
                                this.path = null;
                                return true;
                            }

                            if (++i > 3) {
                                break;
                            }

                            Path pathx = this.npc.m_21573_().m_7864_(blockPos1, 0);
                            if (loadedPath(serverLevel, pathx)) {
                                this.target = blockPos1;
                                this.path = pathx;
                                return true;
                            }
                        }
                    }

                    return false;
                }
            } else {
                return false;
            }
        } else {
            return false;
        }
    }

    @Override
    public void m_8056_() {
        long l = this.npc.m_9236_().m_46467_();
        this.restUntil = 0L;
        this.leaving = false;
        this.arriveBy = l + 220L;
        this.npc.agenda().plan(SurvivorAgenda.Purpose.RETURN, SurvivorAgenda.Activity.HOME, this.target, null, 11);
        this.nextSafetyCheck = l;
        if (this.path == null) {
            this.arrive(l);
        } else if (!this.npc.m_21573_().m_26536_(this.path, 0.82)) {
            this.arriveBy = l;
        }
    }

    @Override
    public boolean m_8045_() {
        if (this.target != null && this.npc.routeIdle() && this.npc.m_9236_() instanceof ServerLevel serverLevel && available(serverLevel, this.target)) {
            long l = serverLevel.m_46467_();
            if (this.leaving) {
                return l < this.arriveBy && !this.closeToCenter(this.target) && !this.npc.m_21573_().m_26571_();
            } else {
                if (l >= this.nextSafetyCheck) {
                    this.nextSafetyCheck = l + 10L;
                    if (unsafeAt(serverLevel, this.target) || unsafeAt(serverLevel, this.npc.m_20183_())) {
                        return this.leaveWave(serverLevel, l);
                    }

                    if (this.physicalThreat(serverLevel) || !shelter(serverLevel, this.target)) {
                        return false;
                    }
                }

                return this.restUntil > 0L
                    ? l < this.restUntil && this.closeToCenter(this.target)
                    : l < this.arriveBy && (this.closeToCenter(this.target) || !this.npc.m_21573_().m_26571_());
            }
        } else {
            return false;
        }
    }

    @Override
    public boolean m_183429_() {
        return true;
    }

    @Override
    public void m_8037_() {
        if (this.target != null && !this.leaving) {
            long l = this.npc.m_9236_().m_46467_();
            if (this.restUntil == 0L && this.closeToCenter(this.target)) {
                this.arrive(l);
            }

            if (this.restUntil > 0L && l % 45L == 0L) {
                Direction direction = Plane.HORIZONTAL.m_235690_(this.npc.m_217043_());
                this.npc
                    .m_21563_()
                    .m_24946_(
                        this.target.m_123341_() + 0.5 + direction.m_122429_() * 5,
                        this.npc.m_20188_(),
                        this.target.m_123343_() + 0.5 + direction.m_122431_() * 5
                    );
            }
        }
    }

    private boolean leaveWave(ServerLevel serverLevel, long l) {
        BlockPos blockPos = RESTING.remove(this.npc);
        if (this.physicalThreat(serverLevel)) {
            return false;
        } else {
            int i = 0;
            BlockPos blockPos1 = this.npc.m_20183_();
            List list = probes(blockPos1);

            for (int j = list.size() - 1; j >= 0; j--) {
                BlockPos blockPos2 = (BlockPos)list.get(j);
                if (this.npc.m_21444_(blockPos2)
                    && !(blockPos2.m_123331_(blockPos1) < 16.0)
                    && !unsafeAt(serverLevel, blockPos2)
                    && canStand(serverLevel, blockPos2)) {
                    if (++i > 3) {
                        break;
                    }

                    Path pathx = this.npc.m_21573_().m_7864_(blockPos2, 0);
                    if (loadedPath(serverLevel, pathx) && this.npc.m_21573_().m_26536_(pathx, 0.96)) {
                        CampRecovery.plannedDeparture(serverLevel, this.npc, blockPos);
                        this.leaving = true;
                        this.target = blockPos2;
                        this.arriveBy = l + 220L;
                        return true;
                    }
                }
            }

            return false;
        }
    }

    private void arrive(long l) {
        this.npc.m_21573_().m_26573_();
        RESTING.put(this.npc, this.target);
        this.npc.agenda().camp = this.target.m_7949_();
        this.npc.agenda().plan(SurvivorAgenda.Purpose.RECOVER, SurvivorAgenda.Activity.CAMP, this.target, null, 18);
        this.restUntil = l + 360L;
    }

    @Override
    public void m_8041_() {
        long l = this.npc.m_9236_().m_46467_();
        RESTING.remove(this.npc);
        // Keep a suspended camp on the agenda when the player leaves or starts a dialogue.
        if (this.npc.agenda().activity == SurvivorAgenda.Activity.CAMP && l >= this.restUntil) this.npc.agenda().pause(1);
        this.npc.m_21573_().m_26573_();
        this.npc.getPersistentData().m_128356_("shootermode_camp_retry_after", l + (this.restUntil > 0L ? 1200 : 240) + this.npc.m_217043_().m_188503_(401));
        this.target = null;
        this.path = null;
        this.restUntil = 0L;
    }

    private boolean closeToCenter(BlockPos blockPos) {
        return this.npc.m_20275_(blockPos.m_123341_() + 0.5, blockPos.m_123342_(), blockPos.m_123343_() + 0.5) <= 1.44;
    }

    private boolean unsafe(ServerLevel serverLevel, BlockPos blockPos) {
        return blockPos != null && unsafeAt(serverLevel, blockPos) || unsafeAt(serverLevel, this.npc.m_20183_()) || this.physicalThreat(serverLevel);
    }

    private boolean physicalThreat(ServerLevel serverLevel) {
        return this.npc.m_21188_() != null && this.npc.f_19797_ - this.npc.m_21213_() < 60
            ? true
            : !serverLevel.m_6443_(
                    Mob.class,
                    this.npc.m_20191_().m_82377_(7.0, 3.0, 7.0),
                    mob -> mob instanceof Enemy && mob.m_6084_() && this.npc.m_20280_(mob) <= 49.0 && this.npc.m_21574_().m_148306_(mob)
                )
                .isEmpty();
    }

    private static boolean unsafeAt(ServerLevel serverLevel, BlockPos blockPos) {
        return SurvivalEvents.waveThreatAt(serverLevel, blockPos);
    }

    private static boolean available(ServerLevel serverLevel, BlockPos blockPos) {
        return !serverLevel.m_151570_(blockPos)
            && serverLevel.m_6857_().m_61937_(blockPos)
            && serverLevel.m_7726_().m_7131_(blockPos.m_123341_() >> 4, blockPos.m_123343_() >> 4) != null
            && serverLevel.m_143340_(blockPos);
    }

    static boolean loadedPath(ServerLevel serverLevel, Path path) {
        if (path != null && path.m_77403_()) {
            for (int i = 0; i < path.m_77398_(); i++) {
                if (!available(serverLevel, path.m_77375_(i).m_77288_())) {
                    return false;
                }
            }

            return true;
        } else {
            return false;
        }
    }

    static List<BlockPos> probes(BlockPos blockPos) {
        ArrayList arrayList = new ArrayList(RINGS.length * HEIGHTS.length);

        for (int[] i : RINGS) {
            for (int j : HEIGHTS) {
                arrayList.add(blockPos.m_7918_(i[0], j, i[1]));
            }
        }

        return List.copyOf(arrayList);
    }

    static boolean shelter(SurvivorCamp.ShelterView shelterView, BlockPos blockPos) {
        if (shelterView.standing(blockPos) && shelterView.roof(blockPos)) {
            int i = 0;

            for (Direction direction : Plane.HORIZONTAL) {
                BlockPos blockPos1 = blockPos.m_121945_(direction);
                if (shelterView.standing(blockPos1) && shelterView.roof(blockPos1)) {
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

    static boolean canStand(ServerLevel serverLevel, BlockPos blockPos) {
        if (available(serverLevel, blockPos) && blockPos.m_123342_() > serverLevel.m_141937_() && blockPos.m_123342_() + 2 < serverLevel.m_151558_()) {
            BlockPos blockPos1 = blockPos.m_7495_();
            BlockState blockState = serverLevel.m_8055_(blockPos1);
            return blockState.m_60819_().m_76178_()
                && !blockState.m_204336_(BlockTags.f_13087_)
                && !blockState.m_60713_(Blocks.f_50450_)
                && !blockState.m_60713_(Blocks.f_50128_)
                && !blockState.m_60713_(Blocks.f_152499_)
                && blockState.m_60783_(serverLevel, blockPos1, Direction.UP)
                && serverLevel.m_8055_(blockPos).m_60795_()
                && serverLevel.m_8055_(blockPos.m_7494_()).m_60795_();
        } else {
            return false;
        }
    }

    static boolean shelter(final ServerLevel serverLevel, BlockPos blockPos) {
        return shelter(new SurvivorCamp.ShelterView() {
            @Override
            public boolean standing(BlockPos blockPos1) {
                return SurvivorCamp.canStand(serverLevel, blockPos1);
            }

            @Override
            public boolean roof(BlockPos blockPos1) {
                for (int i = 2; i <= 6 && blockPos1.m_123342_() + i < serverLevel.m_151558_(); i++) {
                    BlockPos blockPos2 = blockPos1.m_6630_(i);
                    BlockState blockState = serverLevel.m_8055_(blockPos2);
                    if (blockState.m_204336_(BlockTags.f_13035_)) {
                        return false;
                    }

                    if (blockState.m_60783_(serverLevel, blockPos2, Direction.DOWN)) {
                        return true;
                    }
                }

                return false;
            }
        }, blockPos);
    }

    interface ShelterView {
        boolean standing(BlockPos blockPos);

        boolean roof(BlockPos blockPos);
    }
}
