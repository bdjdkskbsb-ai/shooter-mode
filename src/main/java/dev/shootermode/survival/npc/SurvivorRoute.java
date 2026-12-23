package dev.shootermode.survival.npc;

import dev.shootermode.survival.SurvivalEvents;
import dev.shootermode.survival.npc.SurvivorAgenda.Activity;
import dev.shootermode.survival.npc.SurvivorAgenda.Purpose;
import dev.shootermode.survival.npc.SurvivorSatchel.Kind;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.level.pathfinder.Path;

/** Lowest-priority movement owner in active survival. Dialogue, boarding and the camp goal preempt it. */
final class SurvivorRoute extends Goal {
    private static final int[][] OFFSETS = {
        {10, 0}, {-7, 7}, {0, -10}, {7, 7}, {-10, 0}, {7, -7}, {0, 10}, {-7, -7},
        {5, 2}, {-4, 12}, {-4, -4}, {12, 4}, {-5, -2}, {4, -12}, {4, 4}, {-12, -4}
    };
    private static final int[] HEIGHTS = {0, 1, -1, 2, -2};
    private final SurvivorNpc npc;
    private BlockPos movingTo;

    SurvivorRoute(SurvivorNpc npc) {
        this.npc = npc;
        this.m_7021_(EnumSet.of(Flag.MOVE));
    }

    static void importJourney(SurvivorNpc npc, SurvivorAgenda state) {
        CompoundTag tag = npc.getPersistentData();
        if (tag.m_128471_("shootermode_route_return") && npc.m_21536_()) {
            state.plan(Purpose.RETURN, Activity.HOME, npc.routeHome(), null, 18);
        } else if (tag.m_128425_("shootermode_route_point", 4)) {
            BlockPos point = BlockPos.m_122022_(tag.m_128454_("shootermode_route_point"));
            if (npc.m_21444_(point)) state.plan(Purpose.EXPLORE, Activity.WALK, point, null, 18);
        }
    }

    @Override public boolean m_8036_() { return npc.routineReady(); }
    @Override public boolean m_8045_() { return npc.routineReady(); }
    @Override public boolean m_183429_() { return true; }

    @Override
    public void m_8041_() {
        stopMoving(); // Persist the intention, never the transient path.
    }

    @Override
    public void m_8037_() {
        if (!(npc.m_9236_() instanceof ServerLevel level) || Math.floorMod(level.m_46467_() + npc.m_19879_(), 20) != 0
            || !npc.routineReady()) return;
        // GroundPathNavigation cannot start a path in the air, including the first ticks after
        // spawning. Wait for footing instead of blacklisting a reachable location for a minute.
        if (!npc.m_20096_() && !npc.m_20072_() && !npc.m_20077_()) return;
        SurvivorAgenda state = npc.agenda();
        if (state.seconds > 0) state.seconds--;
        if (state.activity == Activity.CAMP) {
            // The camp goal owns its own transient state. A reloaded camper can finish the saved rest.
            state.activity = Activity.REST;
        }
        if (wave(level, state)) return;
        if (consume(level, state)) return;
        if (state.pack.equipBetter(npc)) {
            state.reward(2);
            signal(level, ParticleTypes.f_123748_);
        }
        if (state.activity == Activity.REST) {
            if (near(state.target, 2.5) && state.seconds > 0 && state.fatigue > 100 && SurvivorCamp.canStand(level, npc.m_20183_())) {
                state.rest();
                return;
            }
            state.pause(1);
        }
        if (state.activity == Activity.HELP) {
            help(level, state);
            return;
        }
        if (state.purpose == Purpose.DROP || state.activity != Activity.COLLECT && state.activity != Activity.SEARCH
            && state.fatigue < SurvivorAgenda.TIRED) {
            if (delivery(level, state)) return;
        }
        if (state.activity == Activity.COLLECT || state.activity == Activity.SEARCH) {
            gather(level, state);
            return;
        }
        if (state.delay == 0) {
            state.delay = 5 + Math.floorMod(npc.m_19879_(), 3);
            SurvivorNpc friend = request(level, state);
            if (friend != null) {
                state.plan(Purpose.ASSIST, Activity.HELP, friend.m_20183_(), friend.m_20148_(), 12);
                help(level, state);
                return;
            }
            if (state.fatigue < SurvivorAgenda.TIRED || state.hunger >= SurvivorAgenda.HUNGRY) {
                SurvivorSupplies.Find found = SurvivorSupplies.nearby(level, npc, state);
                if (found != null) {
                    Purpose reason = switch (found.kind()) {
                        case TREASURE, ARMOR -> Purpose.SALVAGE;
                        case MEDICINE -> Purpose.RECOVER;
                        case FOOD -> Purpose.PROVISION;
                        case SUPPLY -> Purpose.GATHER;
                        default -> need(state); // A sealed cache does not reveal what is inside.
                    };
                    state.plan(reason, Activity.COLLECT, found.pos(), found.item(), 16);
                    gather(level, state);
                    return;
                }
            }
        }
        if (state.activity == Activity.HOME || state.activity == Activity.WALK) {
            travel(level, state);
            return;
        }
        if (state.seconds > 0) return;
        SurvivorNpc leader = npc.partyLeader();
        if (leader != null) {
            follow(level, state, leader);
        } else if (state.fatigue >= SurvivorAgenda.TIRED || state.visits > 0 && state.visits % 3 == 0 && state.activity == Activity.LOOK) {
            returnHome(level, state);
        } else {
            explore(level, state);
        }
    }

    private boolean delivery(ServerLevel level, SurvivorAgenda state) {
        SupplyDrop.Notice notice = SupplyDrop.notice(level, npc);
        if (state.purpose == Purpose.DROP) {
            if (notice != null && notice.id().equals(state.lastDrop) && notice.site().equals(state.target)
                && (state.activity == Activity.COLLECT || state.activity == Activity.SEARCH)) {
                gather(level, state);
                return true;
            }
            // Another visitor finished, the signal expired, or this NPC has already tried once.
            stopMoving();
            state.plan(need(state), Activity.PAUSE, null, null, 1);
            return true;
        }
        if (notice == null || notice.id().equals(state.lastDrop) || state.avoids(notice.site())
            || !net.minecraftforge.event.ForgeEventFactory.getMobGriefingEvent(level, npc)) return false;
        SurvivorNpc leader = npc.partyLeader();
        boolean withGroup = leader != null && notice.id().equals(leader.agenda().lastDrop)
            && leader.agenda().purpose == Purpose.DROP && npc.m_20280_(leader) < 144 && npc.m_142582_(leader);
        if (!withGroup && !SurvivorSupplies.visible(level, npc, notice.site())) return false;
        state.lastDrop = notice.id();
        state.plan(Purpose.DROP, Activity.COLLECT, notice.site(), null, 22);
        signal(level, ParticleTypes.f_175828_);
        gather(level, state);
        return true;
    }

    private boolean wave(ServerLevel level, SurvivorAgenda state) {
        if (!SurvivalEvents.waveThreatAt(level, npc.m_20183_())) {
            state.heardWave = false;
        } else {
            long wave = SurvivalEvents.activeWaveSerial(level);
            // A local notice is a brief interruption. It must not freeze needs for the entire event.
            if (!state.heardWave && (wave == 0 || state.lastWave != wave)) {
                state.alerts++;
                state.plan(Purpose.ALERT, Activity.WAVE, null, null, 6);
                stopMoving();
                signal(level, ParticleTypes.f_123758_);
            }
            state.heardWave = true;
            if (wave > 0) state.lastWave = wave;
            if (state.activity == Activity.WAVE && state.seconds > 0) return true;
        }
        if (state.activity == Activity.WAVE) state.plan(need(state), Activity.PAUSE, null, null, 1);
        return false;
    }

    private boolean consume(ServerLevel level, SurvivorAgenda state) {
        if ((state.activity == Activity.EAT || state.activity == Activity.HEAL) && state.seconds > 0) return true;
        if (npc.m_21223_() + 2.0F <= npc.m_21233_() && state.medicineDelay == 0 && state.pack.consume(npc, Kind.MEDICINE)) {
            state.treatments++;
            state.medicineDelay = 20;
            state.plan(Purpose.RECOVER, Activity.HEAL, null, null, 2);
            signal(level, ParticleTypes.f_123750_);
        } else if (state.hunger >= SurvivorAgenda.HUNGRY && state.pack.consume(npc, Kind.FOOD)) {
            state.hunger = Math.max(0, state.hunger - 490);
            state.meals++;
            state.plan(Purpose.PROVISION, Activity.EAT, null, null, 2);
            signal(level, ParticleTypes.f_123748_);
        } else return false;
        stopMoving();
        return true;
    }

    private Purpose need(SurvivorAgenda state) {
        if (npc.m_21223_() + 2 <= npc.m_21233_() && state.pack.count(Kind.MEDICINE) == 0) return Purpose.RECOVER;
        if (state.hunger >= SurvivorAgenda.HUNGRY) return Purpose.PROVISION;
        return state.pack.count(Kind.FOOD) < 2 || state.pack.count(Kind.SUPPLY) == 0 ? Purpose.GATHER : Purpose.EXPLORE;
    }

    private void gather(ServerLevel level, SurvivorAgenda state) {
        if (!SurvivorSupplies.loaded(level, state.target) || !npc.m_21444_(state.target)) {
            fail(state);
        } else if (!near(state.target, 2.15)) {
            if (state.activity == Activity.SEARCH || state.seconds <= 0 || !move(level, state.target)) fail(state);
        } else if (state.activity != Activity.SEARCH) {
            stopMoving();
            state.activity = Activity.SEARCH;
            state.seconds = 2;
            look(state.target);
        } else if (state.seconds == 0) {
            if (SurvivorSupplies.collect(level, npc, state)) {
                state.remember(state.target);
                state.reward(2);
                state.pause(1);
                signal(level, ParticleTypes.f_123748_);
            } else fail(state);
        }
    }

    private Kind requested(SurvivorAgenda state, SurvivorNpc ally) {
        if (!npc.companionOf(ally) || npc.m_20280_(ally) > 144 || !npc.m_142582_(ally)) return Kind.NONE;
        SurvivorAgenda theirs = ally.agenda();
        if (ally.m_21223_() + 2 <= ally.m_21233_() && theirs.pack.count(Kind.MEDICINE) == 0
            && state.pack.count(Kind.MEDICINE) > 0 && npc.m_21223_() + 2 > npc.m_21233_()) return Kind.MEDICINE;
        if (theirs.hunger >= SurvivorAgenda.HUNGRY && theirs.pack.count(Kind.FOOD) == 0
            && state.hunger < SurvivorAgenda.HUNGRY && state.pack.count(Kind.FOOD) > 1) return Kind.FOOD;
        return Kind.NONE;
    }

    private SurvivorNpc request(ServerLevel level, SurvivorAgenda state) {
        if (npc.currentPartySize() < 2 || state.pack.count(Kind.MEDICINE) == 0 && state.pack.count(Kind.FOOD) <= 1) return null;
        List<SurvivorNpc> nearby = new ArrayList<>();
        level.m_260826_(EntityTypeTest.m_156916_(SurvivorNpc.class), npc.m_20191_().m_82377_(12, 4, 12),
            other -> npc.companionOf(other), nearby, 3);
        SurvivorNpc hungry = null;
        for (SurvivorNpc other : nearby) {
            if (state.avoids(other.m_20183_())) continue;
            Kind kind = requested(state, other);
            if (kind == Kind.MEDICINE) return other;
            if (kind == Kind.FOOD) hungry = other;
        }
        return hungry;
    }

    private void help(ServerLevel level, SurvivorAgenda state) {
        if (state.seconds <= 0 || state.subject == null || !(level.m_8791_(state.subject) instanceof SurvivorNpc ally)) {
            fail(state);
            return;
        }
        Kind want = requested(state, ally);
        state.target = ally.m_20183_();
        if (want == Kind.NONE) {
            stopMoving();
            state.pause(2);
        } else if (npc.m_20280_(ally) > 6.25) {
            if (!move(level, state.target)) fail(state);
        } else if (state.pack.giveOne(ally.agenda().pack, want)) {
            stopMoving();
            state.reward(3);
            state.assists++;
            state.pause(3);
            signal(level, ParticleTypes.f_123750_);
        } else fail(state);
    }

    private void follow(ServerLevel level, SurvivorAgenda state, SurvivorNpc leader) {
        SurvivorAgenda group = leader.agenda();
        BlockPos meeting = leader.m_20183_();
        if (SurvivorCamp.resting(leader) || group.activity == Activity.REST) {
            if (near(meeting, 4)) {
                beginRest(state, npc.m_20183_());
                return;
            }
        } else if (group.target != null && npc.m_21444_(group.target) && npc.m_20280_(leader) < 64
            && (group.activity == Activity.HOME || group.activity == Activity.WALK || group.activity == Activity.COLLECT)) {
            meeting = group.target;
        }
        state.plan(Purpose.PARTY, Activity.FOLLOW, meeting, leader.m_20148_(), 2);
        if (!near(meeting, 4) && !state.avoids(meeting)) {
            if (!move(level, meeting)) fail(state);
        } else {
            stopMoving();
            look(leader.m_20183_());
        }
    }

    private void returnHome(ServerLevel level, SurvivorAgenda state) {
        BlockPos home = npc.m_21536_() ? npc.routeHome() : npc.m_20183_();
        if (state.camp != null && !state.avoids(state.camp) && npc.m_21444_(state.camp)
            && SurvivorCamp.shelter(level, state.camp)) home = state.camp;
        if (state.avoids(home) || !SurvivorCamp.canStand(level, home)) {
            if (SurvivorCamp.canStand(level, npc.m_20183_())) beginRest(state, npc.m_20183_());
            else explore(level, state);
            return;
        }
        state.plan(Purpose.RETURN, Activity.HOME, home, null, 20);
        travel(level, state);
    }

    private void beginRest(SurvivorAgenda state, BlockPos pos) {
        stopMoving();
        state.plan(Purpose.RECOVER, Activity.REST, pos, null, 22);
    }

    private void explore(ServerLevel level, SurvivorAgenda state) {
        BlockPos anchor = npc.m_21536_() ? npc.routeHome() : npc.m_20183_();
        BlockPos fallback = null;
        boolean seekShelter = state.camp == null && state.fatigue >= 360;
        for (int attempt = 0; attempt < 4; attempt++) {
            int[] d = OFFSETS[Math.floorMod(state.offset++, OFFSETS.length)];
            for (int dy : HEIGHTS) {
                BlockPos pos = anchor.m_7918_(d[0], dy, d[1]);
                if (!npc.m_21444_(pos) || state.visited(pos) || state.avoids(pos)
                    || near(pos, 3) || !SurvivorCamp.canStand(level, pos)) continue;
                if (fallback == null) fallback = pos;
                if (seekShelter && (!SurvivorCamp.shelter(level, pos) || !SurvivorSupplies.visible(level, npc, pos))) break;
                state.plan(need(state), Activity.WALK, pos, null, 18);
                travel(level, state);
                return;
            }
        }
        if (fallback == null) state.pause(6);
        else {
            state.plan(need(state), Activity.WALK, fallback, null, 18);
            travel(level, state);
        }
    }

    private void travel(ServerLevel level, SurvivorAgenda state) {
        if (state.seconds <= 0 || !SurvivorSupplies.loaded(level, state.target) || !npc.m_21444_(state.target)) {
            fail(state);
        } else if (!near(state.target, 2)) {
            if (!move(level, state.target)) fail(state);
        } else if (state.activity == Activity.HOME) {
            beginRest(state, state.target);
        } else {
            stopMoving();
            state.visits++;
            state.remember(state.target);
            if (SurvivorCamp.shelter(level, state.target)) state.camp = state.target;
            if (state.visits <= OFFSETS.length) state.reward(1);
            state.plan(state.purpose, Activity.LOOK, state.target, null, 3);
        }
    }

    private boolean move(ServerLevel level, BlockPos target) {
        if (!SurvivorSupplies.loaded(level, target) || !npc.m_21444_(target)
            || npc.m_20183_().m_123331_(target) > 42 * 42) return false;
        if (target.equals(movingTo) && !npc.m_21573_().m_26571_()) return true;
        Path path = npc.m_21573_().m_7864_(target, 1);
        if (!SurvivorCamp.loadedPath(level, path) || !npc.m_21573_().m_26536_(path, 0.88)) return false;
        movingTo = target;
        return true;
    }

    private void fail(SurvivorAgenda state) {
        stopMoving();
        state.fail();
    }

    private void stopMoving() {
        npc.m_21573_().m_26573_();
        movingTo = null;
    }

    private boolean near(BlockPos pos, double distance) {
        return pos != null && pos.m_203195_(npc.m_20182_(), distance);
    }

    private void look(BlockPos pos) {
        npc.m_21563_().m_24946_(pos.m_123341_() + 0.5, pos.m_123342_() + 0.5, pos.m_123343_() + 0.5);
    }

    private void signal(ServerLevel level, SimpleParticleType particle) {
        level.m_8767_(particle, npc.m_20185_(), npc.m_20188_() + 0.3, npc.m_20189_(), 2, 0.2, 0.1, 0.2, 0.02);
    }
}
