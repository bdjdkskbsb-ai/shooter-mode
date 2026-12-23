package dev.shootermode.survival;

import dev.shootermode.net.Net;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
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
    private static final int WINDOW = 24;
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
            if (!FieldMovement.loaded(p.m_284548_(), x, y, z)
                    || !supportAt(p.m_284548_(), x, y, z)) return;
            attempts.put(p, new Attempt(x, z, y, p.m_20142_(), now));
        } else if (a != null && !a.locked && now >= a.jump && now - a.jump <= WINDOW) {
            if ("release".equals(action)) {
                a.released = true;
            } else if ("ledge".equals(action) && a.released) {
                a.locked = true; // Spend this jump even if the route is invalid.
                if (p.m_20096_() || p.f_19789_ > 2.4F) return;
                // A second press may reach the server just before contact, including descent after crossing a gap.
                a.contactUntil = Math.min(a.jump + WINDOW, now + 3);
            }
        }
    }

    /** A surface comes from the actual collision shape, not the block's integer coordinates or sturdy-face flag. */
    private static boolean safeBlock(ServerLevel level, BlockPos pos) {
        if (!level.m_6857_().m_61937_(pos)) return false;
        BlockState state = level.m_8055_(pos);
        return !SurvivalEntry.danger(state) && state.m_60819_().m_76178_();
    }

    private static double overlap(double a, double b, double c, double d) {
        return Math.max(0, Math.min(b, d) - Math.max(a, c));
    }

    /** Minecraft supports a standing entity on any real positive-area collision surface beneath its footprint. */
    private static double supportArea(ServerLevel level, BlockPos block, double x, double top, double z) {
        if (!safeBlock(level, block)) return 0;
        double area = 0;
        for (AABB box : level.m_8055_(block).m_60812_(level, block).m_83299_()) {
            if (Math.abs(block.m_123342_() + box.f_82292_ - top) > .045) continue;
            area += overlap(x - .29, x + .29, block.m_123341_() + box.f_82288_, block.m_123341_() + box.f_82291_)
                * overlap(z - .29, z + .29, block.m_123343_() + box.f_82290_, block.m_123343_() + box.f_82293_);
        }
        return area;
    }

    private static boolean support(ServerLevel level, BlockPos block, double x, double top, double z) {
        return supportArea(level, block, x, top, z) > .001;
    }

    private static boolean supportAt(ServerLevel level, double x, double y, double z) {
        int baseY = (int)Math.floor(y);
        double area = 0;
        for (int bx = (int)Math.floor(x - .29); bx <= (int)Math.floor(x + .29); bx++) {
            for (int bz = (int)Math.floor(z - .29); bz <= (int)Math.floor(z + .29); bz++) {
                for (int by = baseY - 2; by <= baseY; by++) {
                    area += supportArea(level, new BlockPos(bx, by, bz), x, y, z);
                }
            }
        }
        return area > .001;
    }

    /** Measure the actual face of a collision box, not the containing block's boundary.
     * Panes and bars can be contacted after entering their block coordinate. */
    private static boolean contact(ServerLevel level, BlockPos face, double x, double y, double z, int dx, int dz) {
        for (int h = (int)Math.floor(y); h <= (int)Math.floor(y + 1.5); h++) {
            BlockPos pos = new BlockPos(face.m_123341_(), h, face.m_123343_());
            if (!safeBlock(level, pos)) return false;
            for (AABB box : level.m_8055_(pos).m_60812_(level, pos).m_83299_()) {
                double bx = pos.m_123341_(), bz = pos.m_123343_();
                double gap = dx > 0 ? bx + box.f_82288_ - x : dx < 0 ? x - (bx + box.f_82291_)
                    : dz > 0 ? bz + box.f_82290_ - z : z - (bz + box.f_82293_);
                double lateral = dx != 0 ? overlap(z - .3, z + .3, bz + box.f_82290_, bz + box.f_82293_)
                    : overlap(x - .3, x + .3, bx + box.f_82288_, bx + box.f_82291_);
                if (gap >= .275 && gap <= .66 && lateral > .015
                        && overlap(y + .05, y + 1.5, h + box.f_82289_, h + box.f_82292_) > .08) return true;
            }
        }
        return false;
    }

    private static Route route(ServerPlayer p, Attempt a) {
        double x = p.m_20185_(), y = p.m_20186_(), z = p.m_20189_();
        double yaw = Math.toRadians(p.m_146908_());
        double forwardX = -Math.sin(yaw), forwardZ = Math.cos(yaw);
        int dx = Math.abs(forwardX) > .79 ? (int)Math.signum(forwardX) : 0;
        int dz = Math.abs(forwardZ) > .79 ? (int)Math.signum(forwardZ) : 0;
        if ((dx == 0 && dz == 0) || y < a.floor - 1.55 || y > a.floor + 1.5
                || Math.hypot(x - a.x, z - a.z) > (a.sprint ? 6.0 : 4.5)
                || (x - a.x) * dx + (z - a.z) * dz < -.02) return null;
        int ix = (int)Math.floor(x), iz = (int)Math.floor(z);
        ServerLevel level = p.m_284548_();
        if (!FieldMovement.loaded(level, x, y, z)) return null;
        // Look in the player's containing cell and its forward neighbor. The former covers thin internal faces;
        // the latter covers ordinary full blocks. Including lateral footprint cells also works along seams.
        for (int step = 0; step <= 1; step++) {
            int minX = dx == 0 ? (int)Math.floor(x - .29) : ix + step * dx;
            int maxX = dx == 0 ? (int)Math.floor(x + .29) : minX;
            int minZ = dz == 0 ? (int)Math.floor(z - .29) : iz + step * dz;
            int maxZ = dz == 0 ? (int)Math.floor(z + .29) : minZ;
            for (int bx = minX; bx <= maxX; bx++) for (int bz = minZ; bz <= maxZ; bz++) {
                BlockPos face = new BlockPos(bx, (int)Math.floor(a.floor), bz);
                if (!contact(level, face, x, y, z, dx, dz)) continue;
                Route candidate = landing(p, a, face, x, y, z);
                if (candidate != null) return candidate;
            }
        }
        return null;
    }

    private static Route landing(ServerPlayer p, Attempt a, BlockPos face, double x, double y, double z) {
        ServerLevel level = p.m_284548_();
        int limit = a.sprint ? 4 : 3;
        for (int h = (int)Math.floor(a.floor + .25) - 1; h <= (int)Math.ceil(a.floor + limit) - 1; h++) {
            BlockPos block = new BlockPos(face.m_123341_(), h, face.m_123343_());
            if (!safeBlock(level, block)) continue;
            var shape = level.m_8055_(block).m_60812_(level, block);
            if (shape.m_83281_()) continue;
            // Each collision box may expose a separate level (stairs, protrusions, mod shapes).
            var heights = new java.util.TreeSet<Double>(java.util.Comparator.reverseOrder());
            for (AABB box : shape.m_83299_()) heights.add(h + box.f_82292_);
            for (double top : heights) {
                if (top < a.floor + 1.45 || top > a.floor + limit + .001 || top < y + .30) continue;
                // Center first, then the actual collision-box centers for off-center tops.
                var points = new java.util.ArrayList<double[]>();
                points.add(new double[]{block.m_123341_() + .5, block.m_123343_() + .5});
                for (AABB box : shape.m_83299_()) {
                    if (Math.abs(h + box.f_82292_ - top) > .01) continue;
                    points.add(new double[]{block.m_123341_() + (box.f_82288_ + box.f_82291_) * .5,
                        block.m_123343_() + (box.f_82290_ + box.f_82293_) * .5});
                }
                for (double[] point : points) {
                    if (!support(level, block, point[0], top, point[1])
                            || Math.hypot(point[0] - x, point[1] - z) > 1.25) continue;
                    Route route = new Route(x, y, z, block, top, face.m_123342_(), point[0], point[1]);
                    if (clear(p, route)) return route;
                }
            }
        }
        return null;
    }

    private static boolean clear(ServerPlayer p, Route r) {
        ServerLevel level = p.m_284548_();
        double top = r.top, tx = r.tx, tz = r.tz;
        if (!FieldMovement.loaded(level, r.x, r.y, r.z) || !support(level, r.support, tx, top, tz)) return false;
        for (int h = (int)Math.floor(top + .002); h <= (int)Math.floor(top + 1.9); h++) {
            if (!safeBlock(level, new BlockPos(r.support.m_123341_(), h, r.support.m_123343_()))) return false;
        }
        for (int h = r.wallBase; h < r.support.m_123342_(); h++) {
            BlockPos segment = new BlockPos(r.support.m_123341_(), h, r.support.m_123343_());
            if (!safeBlock(level, segment)) return false;
            var volume = level.m_8055_(segment).m_60812_(level, segment);
            if (volume.m_83281_() || volume.m_83297_(Direction.Axis.Y) < .5) return false;
        }
        // Continuous swept volumes from actual contact height, rechecked each tick.
        AABB rise = new AABB(r.x - .3, r.y + .002, r.z - .3, r.x + .3, top + 1.98, r.z + .3);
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
        if (a.contactUntil >= now && !p.m_20096_() && p.f_19789_ <= 2.4F) {
            Route candidate = route(p, a);
            if (candidate != null) {
                a.contactUntil = -1;
                a.route = candidate;
                a.start = now;
                a.high = p.m_20186_();
                p.f_19789_ = 0F; // A validated grab catches the existing fall, not a second jump.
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
        double top = r.top;
        double tx = r.tx, tz = r.tz;
        long t = now - a.start;
        if (t < 0 || t > TIMEOUT || y < a.high - (t < 2 ? .80 : .14) || y > top + .38 || p.f_19789_ > .13F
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

    private record Route(double x, double y, double z, BlockPos support, double top, int wallBase, double tx, double tz) {}

    private static final class Attempt {
        final double x, z;
        final double floor;
        final boolean sprint;
        final long jump;
        long start, after, contactUntil = -1;
        double high;
        boolean released, locked, airborne;
        String phase;
        Route route;

        Attempt(double x, double z, double floor, boolean sprint, long jump) {
            this.x = x;
            this.z = z;
            this.floor = floor;
            this.sprint = sprint;
            this.jump = jump;
        }
    }
}
