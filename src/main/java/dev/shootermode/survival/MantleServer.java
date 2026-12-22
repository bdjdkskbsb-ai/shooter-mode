package dev.shootermode.survival;

import dev.shootermode.net.Net;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.network.PacketDistributor;

/** Receives input edges only. Position, sprint, headroom and the whole route are server decisions. */
final class MantleServer {
    private static final WeakHashMap<ServerPlayer, Attempt> attempts = new WeakHashMap<>();
    private static final int WINDOW = 9;
    private static final int TIMEOUT = 32;

    private MantleServer() {}

    static void register() {
        MinecraftForge.EVENT_BUS.addListener(MantleServer::endTick);
        MinecraftForge.EVENT_BUS.addListener(MantleServer::die);
        MinecraftForge.EVENT_BUS.addListener(MantleServer::track);
    }

    private static void die(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) reset(p, true);
    }

    private static void track(PlayerEvent.StartTracking event) {
        if (event.getEntity() instanceof ServerPlayer viewer && event.getTarget() instanceof ServerPlayer p) {
            Attempt a = attempts.get(p);
            if (a != null && a.route != null && a.phase != null) {
                Net.toPlayer(viewer, "fieldMotion", message(p, a.phase, a.sprint));
            }
        }
    }

    private static String message(ServerPlayer p, String phase, boolean sprint) {
        return "climb/" + p.m_20148_() + "/" + phase + "/" + (sprint ? "1" : "0");
    }

    private static void sync(ServerPlayer p, Attempt a, String phase) {
        if (phase.equals(a.phase)) return;
        a.phase = phase;
        Net.CH.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> p),
            new Net.S2C("fieldMotion", message(p, phase, a.sprint)));
    }

    static boolean active(ServerPlayer p) {
        Attempt a = attempts.get(p);
        return a != null && a.route != null;
    }

    static void reset(ServerPlayer p, boolean notify) {
        Attempt a = attempts.remove(p);
        if (a != null && a.route != null && notify) {
            sync(p, a, "end");
        }
    }

    private static boolean allowed(ServerPlayer p) {
        return FieldMovement.eligible(p) && p.f_36095_ == p.f_36096_
            && p.getForcedPose() == null && p.m_20089_() == Pose.STANDING
            && !p.m_6117_() && !p.m_150110_().f_35935_ && !p.m_6147_();
    }

    static void receive(ServerPlayer p, String action) {
        Attempt a = attempts.get(p);
        if ("cancel".equals(action)) {
            if (a != null && a.route != null) finish(p, a);
            else if (a != null && !a.locked) attempts.remove(p);
            return;
        }
        if (!allowed(p)) return;
        long now = p.m_284548_().m_46467_();
        if ("jump".equals(action)) {
            if (a != null || !p.m_20096_()) return;
            double x = p.m_20185_(), y = p.m_20186_(), z = p.m_20189_();
            int floor = (int)Math.round(y);
            if (Math.abs(y - floor) > .04 || !FieldMovement.loaded(p.m_284548_(), x, y, z)) return;
            BlockPos base = new BlockPos((int)Math.floor(x), floor, (int)Math.floor(z));
            if (!safe(p.m_284548_(), base)) return;
            attempts.put(p, new Attempt(x, z, floor, p.m_20142_(), now));
        } else if (a != null && !a.locked && now >= a.jump && now - a.jump <= WINDOW) {
            if ("release".equals(action)) {
                a.released = true;
            } else if ("ledge".equals(action) && a.released) {
                a.locked = true; // Spend this jump even if the route is invalid.
                if (p.m_20096_() || p.f_19789_ > .01F) return;
                // A quick second press may arrive a tick or two before a running player touches the face.
                a.contactUntil = Math.min(a.jump + WINDOW, now + 2);
            }
        }
    }

    private static boolean safe(ServerLevel level, BlockPos pos) {
        return level.m_6857_().m_61937_(pos) && SurvivalEntry.standing(level, pos);
    }

    private static Route route(ServerPlayer p, Attempt a) {
        double x = p.m_20185_(), y = p.m_20186_(), z = p.m_20189_();
        double yaw = Math.toRadians(p.m_146908_());
        double forwardX = -Math.sin(yaw), forwardZ = Math.cos(yaw);
        int dx = Math.abs(forwardX) > .79 ? (int)Math.signum(forwardX) : 0;
        int dz = Math.abs(forwardZ) > .79 ? (int)Math.signum(forwardZ) : 0;
        if ((dx == 0 && dz == 0) || y < a.floor + .25 || y > a.floor + 1.4
                || Math.hypot(x - a.x, z - a.z) > 2.6 || (x - a.x) * dx + (z - a.z) * dz < -.02) return null;
        int ix = (int)Math.floor(x), iz = (int)Math.floor(z);
        double gap = dx != 0 ? (ix + .5 + dx * .5 - x) * dx : (iz + .5 + dz * .5 - z) * dz;
        ServerLevel level = p.m_284548_();
        if (gap < .299 || gap > .66 || !FieldMovement.loaded(level, x, y, z)) return null;
        BlockPos face = new BlockPos(ix + dx, a.floor, iz + dz);
        for (int height = 2; height <= (a.sprint ? 4 : 3); height++) {
            Route route = new Route(x, z, face, face.m_6630_(height));
            if (clear(p, route)) return route;
        }
        return null;
    }

    private static boolean clear(ServerPlayer p, Route r) {
        ServerLevel level = p.m_284548_();
        int y = r.face.m_123342_(), top = r.landing.m_123342_();
        if (!FieldMovement.loaded(level, r.x, y, r.z) || !safe(level, r.landing)) return false;
        // No floating lips, poles or climbable gaps through a wall.
        for (int i = 0; i < top - y; i++) {
            BlockPos pos = r.face.m_6630_(i);
            if (!level.m_8055_(pos).m_60783_(level, pos, Direction.UP)) return false;
        }
        // Continuous swept volumes, checked again on every step, including the transfer over the edge.
        double tx = r.landing.m_123341_() + .5, tz = r.landing.m_123343_() + .5;
        AABB rise = new AABB(r.x - .3, y + .002, r.z - .3, r.x + .3, top + 1.98, r.z + .3);
        AABB over = new AABB(Math.min(r.x, tx) - .3, top + .002, Math.min(r.z, tz) - .3,
            Math.max(r.x, tx) + .3, top + 1.98, Math.max(r.z, tz) + .3);
        return level.m_45756_(p, rise) && level.m_45756_(p, over);
    }

    // ServerPlayer.doTick temporarily simulates another movement before the connection restores
    // the accepted coordinates. Make decisions after that restoration, never on the speculative pose.
    private static void endTick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || attempts.isEmpty()) return;
        for (ServerPlayer p : attempts.keySet().toArray(ServerPlayer[]::new)) {
            if (p != null && p.m_284548_().m_7654_() == e.getServer()) tick(p);
        }
    }

    private static void tick(ServerPlayer p) {
        Attempt a = attempts.get(p);
        if (a == null) return;
        long now = p.m_284548_().m_46467_();
        if (!allowed(p) || now < a.jump) {
            reset(p, true);
            return;
        }
        if (a.contactUntil >= now && !p.m_20096_() && p.f_19789_ <= .01F) {
            Route candidate = route(p, a);
            if (candidate != null) {
                a.contactUntil = -1;
                a.route = candidate;
                a.start = now;
                a.high = p.m_20186_();
            }
        }
        Route r = a.route;
        if (r == null) {
            if (!p.m_20096_()) a.airborne = true;
            if (p.m_20096_() && (a.airborne || now - a.jump > WINDOW) && now >= a.after) attempts.remove(p);
            return;
        }
        a.airborne = true;
        double x = p.m_20185_(), y = p.m_20186_(), z = p.m_20189_();
        int top = r.landing.m_123342_();
        double tx = r.landing.m_123341_() + .5, tz = r.landing.m_123343_() + .5;
        long t = now - a.start;
        if (t < 0 || t > TIMEOUT || y < a.high - .14 || y > top + .38 || p.f_19789_ > .13F
                || Math.abs(x - r.x) > 1.4 || Math.abs(z - r.z) > 1.4
                || (y < top && Math.hypot(x - r.x, z - r.z) > .42) || !clear(p, r)) {
            finish(p, a);
            return;
        }
        a.high = Math.max(a.high, y);
        if (y < top + .015 && !"over".equals(a.phase)) {
            boolean step = a.sprint && t < 3;
            boolean reach = t < (a.sprint ? 8 : 4);
            sync(p, a, step ? "step" : reach ? "reach" : "pull");
            double speed = step ? .22 : reach ? .145 : .215;
            push(p, 0, Math.min(speed, top + .115 - y), 0);
        } else {
            double d = Math.hypot(tx - x, tz - z);
            if (d < .16 || (tx - x) * (tx - r.x) + (tz - z) * (tz - r.z) < 0) {
                finish(p, a);
                return;
            }
            sync(p, a, "over");
            double scale = Math.min(.17, d) / d;
            push(p, (tx - x) * scale, Math.max(0, Math.min(.08, top + .11 - y)), (tz - z) * scale);
        }
    }

    private static void push(ServerPlayer p, double x, double y, double z) {
        p.m_20334_(x, y, z);
        p.f_8906_.m_9829_(new net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket(p));
    }

    private static void finish(ServerPlayer p, Attempt a) {
        a.route = null;
        a.contactUntil = -1;
        a.locked = true;
        a.after = p.m_284548_().m_46467_() + 5;
        sync(p, a, "end");
        push(p, 0, Math.min(0, p.m_20184_().f_82480_), 0);
    }

    private record Route(double x, double z, BlockPos face, BlockPos landing) {}

    private static final class Attempt {
        final double x, z;
        final int floor;
        final boolean sprint;
        final long jump;
        long start, after, contactUntil = -1;
        double high;
        boolean released, locked, airborne;
        String phase;
        Route route;

        Attempt(double x, double z, int floor, boolean sprint, long jump) {
            this.x = x;
            this.z = z;
            this.floor = floor;
            this.sprint = sprint;
            this.jump = jump;
        }
    }
}
