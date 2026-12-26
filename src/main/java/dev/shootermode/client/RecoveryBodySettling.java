package dev.shootermode.client;

import dev.shootermode.survival.RestingRecoveryBody;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Interaction;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.config.ModConfig;

/** Client-only, bounded near-ground settling, never a physics simulation.
 * The immutable collider, original baked asset and recovery container
 * remain valid at every frame. No pending animation or saved state. */
final class RecoveryBodySettling {
    static final int MAX_ACTIVE=3;
    static final long DURATION_NS=400_000_000L;
    private static final long TICK_NS=50_000_000L;
    private static final ForgeConfigSpec SPEC;
    private static final ForgeConfigSpec.BooleanValue ENABLED;
    static {
        ForgeConfigSpec.Builder b=new ForgeConfigSpec.Builder();
        ENABLED=b.comment("Short original near-ground body settling, purely visual.",
            "False keeps every recovery body static (low-spec mode).").define("settlingAnimation",true);
        SPEC=b.build();
    }
    private static final Map<Interaction,Long> active=new IdentityHashMap<>();
    private static final Set<Interaction> seen=Collections.newSetFromMap(new WeakHashMap<>());
    // A short bounded UUID freshness window spans a rapid untrack/retrack
    // or unsynced initial marker; no pending/reconsidered animation.
    private static final int MAX_RECENT=64;
    private static final Map<UUID,Long> recent=new HashMap<>();
    private static long suppressUntil=-1;
    private static ClientLevel world;

    private RecoveryBodySettling() {}
    static void registerConfig() {
        ModLoadingContext.get().registerConfig(ModConfig.Type.CLIENT,SPEC,"shootermode-recovery-client.toml");
    }
    private static boolean enabled() {
        try { return SPEC.isLoaded() && ENABLED.get(); }
        catch (RuntimeException unavailable) { return false; }
    }
    static void reset() {
        active.clear(); seen.clear(); recent.clear(); suppressUntil=-1; world=null;
    }
    static void left(Interaction e) { active.remove(e); }
    static void maintain(Minecraft mc,long now) {
        if (world!=mc.f_91073_) { reset();world=mc.f_91073_; }
        if (!enabled() || mc.f_91074_==null || world==null || ClientState.inMatch()
                || !FieldUiState.activeGame(mc)) { active.clear();return; }
        active.entrySet().removeIf(entry->{
            Interaction e=entry.getKey();
            long elapsed=now-entry.getValue();
            return elapsed<0 || elapsed>=DURATION_NS || e.m_213877_() || e.m_9236_()!=world;
        });
    }

    static void receive(Minecraft mc,String payload,Set<Interaction> tracked) {
        if (payload==null || payload.length()>256 || mc.f_91073_==null) return;
        try {
            String[] values=payload.split("\\|",-1);
            if(values.length!=5 || !values[0].matches("[0-9]{1,10}")
                    || !values[3].matches("[0-9]{1,19}")) return;
            int id=Integer.parseInt(values[0]);
            UUID uuid=UUID.fromString(values[1]);
            if (!uuid.toString().equals(values[1])) return;
            long sent=Long.parseLong(values[3]);
            RestingRecoveryBody.Axis axis=RestingRecoveryBody.Axis.valueOf(values[4]);
            ClientLevel level=mc.f_91073_;
            if (!level.m_46472_().m_135782_().toString().equals(values[2])) return;
            long now=System.nanoTime();
            maintain(mc,now);
            long game=level.m_46467_();
            if (game<0 || sent<0 || sent>Long.MAX_VALUE-8 || (sent>game && sent-game>3)
                    || (sent<=game && game-sent>=8)) return;
            // The timestamp is now valid. Remember even an untracked or
            // still-unsynced UUID; never reconsider the same fresh pulse
            // on a replacement Interaction client instance.
            recent.entrySet().removeIf(entry->game>=entry.getValue()+8);
            if (recent.containsKey(uuid)) return;
            long expires=sent+8;
            if (game<suppressUntil || recent.size()>=MAX_RECENT) {
                // Do not evict a still-fresh UUID to make room. Suppress
                // arrivals until skipped pulses' freshness windows end.
                suppressUntil=Math.max(suppressUntil,expires);
                return;
            }
            recent.put(uuid,sent);
            if (!(level.m_6815_(id) instanceof Interaction e) || !tracked.contains(e)
                    || e.m_213877_() || e.m_9236_()!=level || !uuid.equals(e.m_20148_())
                    || RestingRecoveryBody.visualAxis(e)!=axis
                    || !RestingRecoveryBody.box(e,axis).equals(e.m_20191_())) return;
            // Mark a known instance even when skipped for config/cap.
            if (!seen.add(e)) return;
            if (!enabled() || !FieldUiState.activeGame(mc) || ClientState.inMatch()
                    || mc.f_91074_==null || active.size()>=MAX_ACTIVE) return;
            long elapsed=Math.max(0,game-sent)*TICK_NS;
            active.put(e,now-elapsed);
        } catch (RuntimeException badOrUnverified) {
            // A malformed/late pulse has no effect on the body or its loot.
        }
    }

    /** Fraction of initial pose remaining. Monotonic elapsed real time,
     * clamped; smoothstep ends with the exact old static transform. */
    static float fraction(Interaction e,long now) {
        Long start=active.get(e);
        if(start==null)return 0;
        long elapsed=now-start;
        if(elapsed<0 || elapsed>=DURATION_NS) {active.remove(e);return 0;}
        double t=(double)elapsed/DURATION_NS;
        return (float)(1-t*t*(3-2*t));
    }
}
