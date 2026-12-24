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
        if (event.getEntity() instanceof ServerPlayer p) {
            MatchMantlePermit.revoke(p,true);
            reset(p, true);
        }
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
        if(a.matchToken==null) {
            Net.CH.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> p),
                new Net.S2C("fieldMotion", message(p, phase, a.sprint)));
        } else {
            Net.CH.send(PacketDistributor.TRACKING_ENTITY.with(() -> p),new Net.S2C("fieldMotion", message(p,phase,a.sprint)));
            // Observer phases never carry grant tokens. Only the owning player receives
            // a generation-bound phase, so stale old-round presentation cannot drive input.
            Net.toPlayer(p,"matchMantle","phase/"+a.matchToken+"/"+phase+"/"+(a.sprint?"1":"0"));
        }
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

    static void resetMatch(ServerPlayer p,String token,boolean notify) {
        Attempt a=attempts.get(p);
        if(a!=null && token.equals(a.matchToken)) reset(p,notify);
    }

    private static boolean allowed(ServerPlayer p,String token) {
        boolean scope=token==null ? !MatchMantlePermit.participant(p) && FieldMovement.eligible(p)
            : MatchMantlePermit.allowed(p,token) && p.m_6084_() && !p.m_213877_() && !p.m_5833_() && !p.m_7500_()
                && p.m_20202_()==null && !p.m_20069_() && !p.m_20077_()
                && p.f_36095_.m_142621_().m_41619_();
        return scope && p.f_36095_ == p.f_36096_
            && p.getForcedPose() == null && p.m_20089_() == Pose.STANDING
            && !p.m_6117_() && !p.m_150110_().f_35935_ && !p.m_6147_();
    }

    static void receive(ServerPlayer p, String action) {
        receive(p,action,null);
    }

    static void receiveMatch(ServerPlayer p,String action,String token) {
        if(!MatchMantlePermit.allowed(p,token)) return;
        receive(p,action,token);
    }

    private static void receive(ServerPlayer p,String action,String token) {
        Attempt a = attempts.get(p);
        if(a!=null && !java.util.Objects.equals(a.matchToken,token)) return;
        if ("cancel".equals(action)) {
            if (a != null && a.route != null) finish(p, a);
            else if (a != null && !a.locked) attempts.remove(p);
            return;
        }
        if (!allowed(p,token)) return;
        long now = p.m_284548_().m_46467_();
        if ("jump".equals(action)) {
            // The previous attempt's short animation cooldown is not an airborne
            // lock once a player has reached a real standing surface. A fresh jump
            // starts from the actual fractional support height, never the old floor.
            if (!p.m_20096_() || (a != null && (a.route != null || !a.airborne))) return;
            double x = p.m_20185_(), y = p.m_20186_(), z = p.m_20189_();
            if (!FieldMovement.loaded(p.m_284548_(), x, y, z)
                    || !supportAt(p.m_284548_(), x, y, z)) return;
            attempts.put(p, new Attempt(x, z, y, p.m_20142_(), now,token));
        } else if (a != null && !a.locked && now >= a.jump && now - a.jump <= WINDOW) {
            if ("release".equals(action)) {
                a.released = true;
            } else if ("ledge".equals(action) && a.released) {
                a.locked = true; // Spend this jump even if the route is invalid.
                if (p.m_20096_() || p.f_19789_ > 2.4F) return;
                // A second press may reach the server just before contact, including descent after crossing a gap.
                a.contactUntil = Math.min(a.jump + WINDOW, now + 3);
                // A genuinely contacted lower lip can be eligible at this accepted server
                // input position, then cross the unchanged fall cap on the next gravity tick.
                // Validate it now, not from stale coordinates or a future fall. All other
                // attempts retain the old end-tick contact window.
                if (p.m_20186_() < a.floor && Float.isFinite(p.f_19789_)
                        && p.f_19789_ >= 0F && p.f_19789_ <= 2.4F) {
                    Route receipt = route(p, a);
                    if (receipt != null && receipt.low && receipt.top < a.floor - .001
                            && literalContact(p, receipt)) catchRoute(p, a, receipt, now);
                }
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
     * Panes and bars can be contacted after entering their block coordinate. Record the
     * encountered block itself rather than assuming a wall starts at the takeoff floor. */
    private static boolean contact(ServerLevel level, BlockPos pos, double x, double y, double z, int dx, int dz, boolean low) {
        if (!safeBlock(level, pos)) return false;
        int h = pos.m_123342_();
        for (AABB box : level.m_8055_(pos).m_60812_(level, pos).m_83299_()) {
            double bx = pos.m_123341_(), bz = pos.m_123343_();
            double gap = dx > 0 ? bx + box.f_82288_ - x : dx < 0 ? x - (bx + box.f_82291_)
                : dz > 0 ? bz + box.f_82290_ - z : z - (bz + box.f_82293_);
            double lateral = dx != 0 ? overlap(z - .3, z + .3, bz + box.f_82290_, bz + box.f_82293_)
                : overlap(x - .3, x + .3, bx + box.f_82288_, bx + box.f_82291_);
            if (gap >= .275 && gap <= .66 && lateral > .015
                    // A low ledge can catch the bottom of the player's actual
                    // collision body on the descending part of the jump. Keep the
                    // original stronger contact requirement for tall climbs.
                    && overlap(y + (low ? .002 : .05), y + 1.5,
                        h + box.f_82289_, h + box.f_82292_) > (low ? .015 : .08)) return true;
        }
        return false;
    }

    /** Literal contact is stricter than the normal small reach allowance: use the
     * actual server player's collision body against the same collision-shape face. */
    private static boolean literalContact(ServerPlayer p, Route r) {
        ServerLevel level=p.m_284548_();
        if(!safeBlock(level,r.anchor)) return false;
        AABB body=p.m_20191_();
        int bx=r.anchor.m_123341_(), by=r.anchor.m_123342_(), bz=r.anchor.m_123343_();
        for(AABB shape:level.m_8055_(r.anchor).m_60812_(level,r.anchor).m_83299_()) {
            double gap=r.dx>0?bx+shape.f_82288_-body.f_82291_ : r.dx<0?body.f_82288_-(bx+shape.f_82291_)
                : r.dz>0?bz+shape.f_82290_-body.f_82293_ : body.f_82290_-(bz+shape.f_82293_);
            double lateral=r.dx!=0?overlap(body.f_82290_,body.f_82293_,bz+shape.f_82290_,bz+shape.f_82293_)
                : overlap(body.f_82288_,body.f_82291_,bx+shape.f_82288_,bx+shape.f_82291_);
            if(gap>=-.005 && gap<=.015 && lateral>.015
                    && overlap(body.f_82289_+.002,Math.min(body.f_82292_,body.f_82289_+1.5),
                        by+shape.f_82289_,by+shape.f_82292_)>.015) return true;
        }
        return false;
    }

    /** The same initialization for a validated contact, leaving subsequent movement
     * entirely in the existing end-tick route/sweep and bounded initial catch checks. */
    private static void catchRoute(ServerPlayer p, Attempt a, Route candidate, long now) {
        a.contactUntil=-1;
        a.route=candidate;
        a.start=now;
        a.high=p.m_20186_();
        p.f_19789_=0F;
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
                // A ledge may hang over one or two empty cells. Only a genuinely
                // reachable collision face can be a grab, whether supported below or not.
                // Some collision shapes extend into the next cell, e.g. a fence
                // reaches 1.5 blocks. Include the cell below the feet; it still
                // must overlap the actual positive-height face of the player.
                for (int h = (int)Math.floor(y) - 1; h <= (int)Math.floor(y + 1.5); h++) {
                    BlockPos anchor = new BlockPos(bx, h, bz);
                    if (!safeBlock(level, anchor)) {
                        if (h < (int)Math.floor(y)) continue;
                        break;
                    }
                    // Broad positive body contact is only a candidate. landing()
                    // rechecks the stronger tall-climb condition when applicable.
                    if (!contact(level, anchor, x, y, z, dx, dz, true)) continue;
                    Route candidate = landing(p, a, anchor, x, y, z, dx, dz);
                    if (candidate != null) return candidate;
                }
            }
        }
        return null;
    }

    private static Route landing(ServerPlayer p, Attempt a, BlockPos anchor, double x, double y, double z, int dx, int dz) {
        ServerLevel level = p.m_284548_();
        int limit = a.sprint ? 4 : 3;
        for (int h = anchor.m_123342_(); h <= (int)Math.ceil(a.floor + limit) - 1; h++) {
            BlockPos block = new BlockPos(anchor.m_123341_(), h, anchor.m_123343_());
            if (!safeBlock(level, block)) continue;
            var shape = level.m_8055_(block).m_60812_(level, block);
            if (shape.m_83281_()) continue;
            // Each collision box may expose a separate level (stairs, protrusions, mod shapes).
            var heights = new java.util.TreeSet<Double>(java.util.Comparator.reverseOrder());
            for (AABB box : shape.m_83299_()) heights.add(h + box.f_82292_);
            for (double top : heights) {
                boolean low = top <= a.floor + 1.55;
                // The old fixed takeoff-relative minimum rejected every full
                // single block, including a real airborne collision after a gap.
                // A low landing may even be below the earlier standing ledge,
                // but must still be physically ABOVE the current feet, on the
                // contacted face, inside the original jump window and cap.
                if (top > a.floor + limit + .001 || top < y + (low ? .018 : .10)
                        || !contact(level, anchor, x, y, z, dx, dz, low)) continue;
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
                    Route route = new Route(x, y, z, block, top, anchor, dx, dz, point[0], point[1], low);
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
        // Preserve the actual grab while lifting, and require an unbroken climb
        // above that face. Air below it is irrelevant; air above would let the
        // player jump from one independent floating block to an unreachable one.
        if (!contact(level, r.anchor, r.x, r.y, r.z, r.dx, r.dz, r.low)) return false;
        for (int h = r.anchor.m_123342_(); h < r.support.m_123342_(); h++) {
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
        if (e.phase != TickEvent.Phase.END) return;
        MatchMantlePermit.tick(e.getServer());
        if(attempts.isEmpty()) return;
        for (ServerPlayer p : attempts.keySet().toArray(ServerPlayer[]::new)) {
            if (p != null && p.m_284548_().m_7654_() == e.getServer()) tick(p);
        }
    }

    private static void tick(ServerPlayer p) {
        Attempt a = attempts.get(p);
        if (a == null) return;
        long now = p.m_284548_().m_46467_();
        if (!allowed(p,a.matchToken) || now < a.jump) {
            reset(p, true);
            return;
        }
        if (a.contactUntil >= now && !p.m_20096_() && p.f_19789_ <= 2.4F) {
            Route candidate = route(p, a);
            if (candidate != null) catchRoute(p,a,candidate,now); // The validated grab catches the existing fall.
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
        // An authoritative route already caught this jump. During an ordinary short
        // server tick stall the owning client may advance several gravity ticks before
        // the next velocity packet. Keep the same validated route only while still
        // airborne, within its original rise/swept geometry and a bounded sag. Never
        // restart it from a new ground/fall or extend the original timeout/height.
        boolean validInitialCatch = (t < 3 || a.recoveringInitial && t <= 8)
            && !p.m_20096_() && y >= r.y - .80
            && y >= a.high - .80 && p.f_19789_ <= 1.0F
            && Math.hypot(x - r.x, z - r.z) < .15
            // A late descending grab may receive one more pre-grab motion packet.
            // Confirm the same anchor still meets the actual body and the lower
            // portion of the rise is clear before applying upward motion.
            && contact(p.m_284548_(), r.anchor, x, y, z, r.dx, r.dz, r.low)
            && p.m_284548_().m_45756_(p, new AABB(x - .3, y + .002, z - .3,
                x + .3, Math.max(r.y, y) + 1.98, z + .3));
        boolean earlyCatch = t < 3 && validInitialCatch;
        // A single accepted pre-grab gravity packet can leave the feet below
        // the original contact height for more than three ticks even while the
        // client is already moving upward at the server's ordinary reach speed.
        // Arm recovery only inside the old acceptance window; after that require
        // measured progress back toward the exact same contact and its original
        // swept clearance. No new jump/route, no height/deadline extension.
        if (earlyCatch && y < r.y - .02 && (a.recoveringInitial || !a.initialRecoveryUsed)) {
            if (!a.recoveringInitial) {
                a.initialRecoveryUsed = true;
                a.recoveryMin = y;
            }
            else a.recoveryMin = Math.min(a.recoveryMin, y);
            a.recoveringInitial = true;
            a.recoveryLast = y;
        } else if (y >= r.y - .02) {
            a.recoveringInitial = false;
        }
        boolean recoveringInitial = t >= 3 && t <= 8 && a.recoveringInitial
            && y < r.y - .02 && a.high <= r.y + .02 && validInitialCatch
            // Some accepted client ticks may repeat during a brief stall; the
            // actual body must nevertheless have gained height since the sag,
            // and cannot descend again during this bounded recovery.
            && y >= a.recoveryMin + .04 && y >= a.recoveryLast - .005;
        if (t >= 3) {
            if (recoveringInitial) a.recoveryLast = Math.max(a.recoveryLast, y);
            else a.recoveringInitial = false;
        }
        boolean initialCatch = earlyCatch || recoveringInitial;
        boolean shortSag = t >= 2 && !p.m_20096_() && y >= r.y - .02
            && y >= a.high - .55 && p.f_19789_ <= .65F;
        boolean fallingOut = (y < a.high - (t < 2 ? .80 : .14) || p.f_19789_ > .13F)
            && !initialCatch && !shortSag;
        if (t < 0 || t > TIMEOUT || fallingOut || y > top + .38
                || Math.abs(x - r.x) > 1.4 || Math.abs(z - r.z) > 1.4
                || (y < top && Math.hypot(x - r.x, z - r.z) > .42) || !clear(p, r)) {
            finish(p, a);
            return;
        }
        if (initialCatch && p.f_19789_ > .13F) p.f_19789_ = 0F;
        a.high = Math.max(a.high, y);
        if (y < top + .015 && !"over".equals(a.phase)) {
            boolean step = a.sprint && t < 3;
            boolean reach = t < (a.sprint ? 8 : 4);
            sync(p, a, step ? "step" : reach ? "reach" : "pull");
            double speed = step ? .22 : reach ? .145 : .215;
            push(p, 0, Math.min(speed, top + .115 - y), 0);
        } else {
            double d = Math.hypot(tx - x, tz - z);
            if (y < top - .06) { // A missed landing cannot start a second rise.
                finish(p, a);
                return;
            }
            sync(p, a, "over");
            if (d < .10) {
                // A narrow pane/fence needs a real landing rather than an early
                // release while a prior sideways velocity packet is in flight.
                // Lower normally under collision and keep the original deadline.
                if (p.m_20096_() && Math.abs(y - top) <= .045
                        && support(p.m_284548_(), r.support, x, top, z)) {
                    finish(p, a);
                } else {
                    push(p, 0, -.075, 0);
                }
                return;
            }
            // Brake smoothly near the validated landing center. This also keeps
            // several extra client ticks of a delayed packet within thin support.
            double scale = Math.min(.14, d * .45) / d;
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

    private record Route(double x, double y, double z, BlockPos support, double top, BlockPos anchor, int dx, int dz, double tx, double tz, boolean low) {}

    private static final class Attempt {
        final double x, z;
        final double floor;
        final boolean sprint;
        final long jump;
        final String matchToken;
        long start, after, contactUntil = -1;
        double high;
        boolean released, locked, airborne, recoveringInitial, initialRecoveryUsed;
        double recoveryMin, recoveryLast;
        String phase;
        Route route;

        Attempt(double x, double z, double floor, boolean sprint, long jump,String matchToken) {
            this.x = x;
            this.z = z;
            this.floor = floor;
            this.sprint = sprint;
            this.jump = jump;
            this.matchToken = matchToken;
        }
    }
}
