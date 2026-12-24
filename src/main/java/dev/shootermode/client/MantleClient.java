package dev.shootermode.client;

import dev.shootermode.net.Net;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;

/** Jump edges in field mode. Camera and animation never decide where the player moves. */
final class MantleClient {
    private static final Map<UUID, Motion> motions = new HashMap<>();
    private static long tick;
    private static long first = -100;
    private static boolean held, released;

    private MantleClient() {}

    static void register() {
        MantleRender.register();
        MinecraftForge.EVENT_BUS.addListener(MantleClient::leave);
    }

    private static void leave(EntityLeaveLevelEvent event) {
        if (event.getLevel().f_46443_ && event.getEntity() instanceof Player p) motions.remove(p.m_20148_());
    }

    static void clear() {
        motions.clear();
        held = released = false;
        first = -100;
    }

    static void resetOwner(Minecraft mc) {
        if(mc.f_91074_!=null) motions.remove(mc.f_91074_.m_20148_());
        first=-100;released=false;held=mc.f_91066_.f_92089_.m_90857_();
    }

    static void tick(Minecraft mc) {
        tick++;
        MatchMantleClient.tick(mc);
        if (!motions.isEmpty()) motions.values().removeIf(m -> tick - m.start > 36);
        if (!SurvivalControls.ready(mc) && !MatchMantleClient.ready(mc)) {
            boolean ownMotion=mc.f_91074_!=null && motions.remove(mc.f_91074_.m_20148_())!=null;
            if(!MatchMantleClient.hasGrant(mc) && ownMotion && mc.m_91403_()!=null && !ClientState.inMatch()) {
                Net.toServer("fieldMotion", "cancel");
            }
            first = -100;
            released = false;
            held = mc.f_91066_.f_92089_.m_90857_();
        }
    }

    private static void sendEdge(Minecraft mc,String action) {
        if(MatchMantleClient.ready(mc)) MatchMantleClient.edge(mc,action);
        else if(SurvivalControls.ready(mc)) Net.toServer("fieldMotion",action);
    }

    static boolean input(Minecraft mc, Input input) {
        LocalPlayer p = mc.f_91074_;
        boolean down = input.f_108572_;
        boolean pressed = down && !held;
        held = down;
        Motion own = motions.get(p.m_20148_());
        if (own != null) {
            first = -100;
            input.f_108566_ = input.f_108567_ = 0;
            input.f_108568_ = input.f_108569_ = input.f_108570_ = input.f_108571_ = input.f_108572_ = false;
            // These phases only arrive after the server validated the particular
            // route and contact. While gripping/pulling, stale vanilla gravity
            // from a delayed velocity update must not turn a held ledge into a
            // fall. Do not propel upward: only the server supplies ascent.
            // "over" retains ordinary collision and gravity for actual landing.
            if (!"over".equals(own.phase)) {
                var velocity = p.m_20184_();
                p.m_20334_(0, Math.max(0, velocity.f_82480_), 0);
            }
            return true;
        }
        if (p.m_6117_() || p.m_20202_() != null || p.m_20069_() || p.m_20077_()) {
            first = -100;
            return false;
        }
        if (pressed && p.m_20096_()) {
            // A new grounded attempt still requires deliberate forward input.
            // Releasing W once airborne must not erase the existing jump edge:
            // server side checks the real ledge, facing and traveled distance.
            first = -100;
            if (input.f_108567_ <= .01F) return false;
            first = tick;
            released = false;
            sendEdge(mc,"jump");
        } else if (tick - first <= 24) {
            if (!down && !released) {
                released = true;
                sendEdge(mc,"release");
            } else if (pressed && released && !p.m_20096_()) {
                first = -100;
                sendEdge(mc,"ledge");
            }
        }
        return false;
    }

    static boolean receive(String message) {
        if (message == null || !message.startsWith("climb/")) return false;
        String[] fields = message.split("/", -1);
        if (fields.length != 4 || fields[1].length() != 36 || !("0".equals(fields[3]) || "1".equals(fields[3]))) return true;
        UUID id;
        try {
            id = UUID.fromString(fields[1]);
        } catch (IllegalArgumentException invalid) {
            return true;
        }
        Minecraft mc=Minecraft.m_91087_();
        if(mc.f_91074_!=null && id.equals(mc.f_91074_.m_20148_())
                && (ClientState.inMatch() || MatchMantleClient.hasGrant(mc))) return true;
        phase(id,fields[2],"1".equals(fields[3]));
        return true;
    }

    static void ownMatchPhase(LocalPlayer player,String phase,boolean sprint) {
        phase(player.m_20148_(),phase,sprint);
    }

    private static void phase(UUID id,String phase,boolean sprint) {
        switch (phase) {
            case "end" -> motions.remove(id);
            case "step", "reach", "pull", "over" -> {
                Motion last = motions.get(id);
                Arms from = last == null ? Arms.REST : last.sample(clock());
                motions.put(id, new Motion(phase, sprint, clock(), from));
            }
        }
    }

    private static double clock() {
        return (double)tick + Minecraft.m_91087_().m_91296_();
    }

    static Arms arms(Player p) {
        if (motions.isEmpty() || p == null || !p.m_6084_()) return null;
        Motion motion = motions.get(p.m_20148_());
        return motion == null ? null : motion.sample(clock());
    }

    record Arms(float right, float left, float knee) {
        static final Arms REST = new Arms(0, 0, 0);
    }

    private record Motion(String phase, boolean sprint, double start, Arms from) {
        private static float ease(float t) {
            float u = Math.min(1, Math.max(0, t));
            return u * u * (3 - 2 * u);
        }

        private static float blend(float source, float target, float t) {
            return source + (target - source) * ease(t);
        }

        Arms sample(double clock) {
            float t = (float)Math.max(0, clock - start);
            return switch (phase) {
                case "step" -> new Arms(blend(from.right, .5F, t / 3), blend(from.left, .18F, t / 3),
                    blend(from.knee, 1, t / 2));
                case "reach" -> new Arms(blend(from.right, 1, t / (sprint ? 2 : 3)),
                    blend(from.left, 1, (t - (sprint ? 2 : 0)) / 3), blend(from.knee, .3F, t / 4));
                case "pull" -> new Arms(blend(from.right, .56F, t / 6), blend(from.left, .56F, t / 6),
                    blend(from.knee, .65F, t / 5));
                default -> new Arms(blend(from.right, .08F, t / 4), blend(from.left, .08F, t / 4),
                    blend(from.knee, 0, t / 4));
            };
        }
    }
}
