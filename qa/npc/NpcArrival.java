package dev.shootermode.survival.npc;

import dev.shootermode.survival.SurvivalEvents;
import dev.shootermode.survival.npc.SurvivorAgenda.Activity;
import dev.shootermode.survival.npc.SurvivorAgenda.Purpose;
import dev.shootermode.survival.npc.SurvivorNpcTypes.Faction;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import static dev.shootermode.survival.npc.NpcField.*;
import static dev.shootermode.survival.npc.NpcMetrics.log;

/** Two rows of identical short paths. Move the player at spawn, then return after 90 ticks. */
@Mod.EventBusSubscriber(modid = "shootermode", value = Dist.CLIENT)
public final class NpcArrival {
    private static final SurvivorNpc[] row = new SurvivorNpc[20];
    private static final BlockPos[] targets = new BlockPos[row.length];
    private static final boolean[] arrived = new boolean[row.length];
    private static final boolean[] lastGrounded = new boolean[row.length];
    private static final boolean[] diagnosed = new boolean[row.length];
    private static int t, unavailable, grounded, failures;
    private static boolean done;

    @SubscribeEvent
    public static void tick(TickEvent.ServerTickEvent event) {
        if (done || event.phase != TickEvent.Phase.END || !"arrival".equals(NpcMetrics.MODE)) return;
        ServerLevel level = event.getServer().m_129783_();
        if (level.m_6907_().size() != 1) return;
        try {
            if (t == 0) require(NpcMetrics.disposable(event.getServer()) && SurvivalEvents.activeIn(level), "guard");
            t++;
            ServerPlayer player = level.m_6907_().get(0);
            if (t == 20) {
                player.m_143403_(GameType.CREATIVE);
                player.m_8999_(level, 768.5, -60, 768.5, 0, 0);
            }
            if (t == 180) {
                for (int i = 0; i < row.length; i++) {
                    int x = i < 10 ? 25 : -10, z = (i % 10 - 5) * 6;
                    BlockPos target = targets[i] = at(x + 6, z);
                    for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
                        level.m_46597_(target.m_7918_(dx, 3, dz), Blocks.f_50705_.m_49966_());
                    }
                    row[i] = spawn(level, at(x, z), Faction.MERCENARY);
                    row[i].agenda().plan(Purpose.EXPLORE, Activity.WALK, target, null, 10);
                }
                player.m_8999_(level, 743.5, -60, 770.5, 0, 0);
                log("START 20 parallel 6-block walks, move player at spawn");
            }
            if (t == 270) player.m_8999_(level, 768.5, -60, 768.5, 0, 0);
            if (t >= 181) {
                for (int i = 0; i < row.length; i++) {
                    SurvivorNpc n = row[i];
                    boolean loaded = SurvivorSupplies.loaded(level, targets[i]);
                    if (n.m_20096_()) grounded++;
                    if (!loaded) unavailable++;
                    if (n.agenda().avoids(targets[i]) && !diagnosed[i]) {
                        diagnosed[i] = true;
                        failures++;
                        log("REJECT t=" + t + " index=" + i + " age=" + n.f_19797_ + " position=" + n.m_20183_()
                            + " previousGround=" + lastGrounded[i] + " ground=" + n.m_20096_() + " loaded=" + loaded + " shelter=" + SurvivorCamp.shelter(level, targets[i]));
                    }
                    if (targets[i].equals(n.agenda().camp)) arrived[i] = true;
                    lastGrounded[i] = n.m_20096_();
                }
            }
            if (t == 395) {
                int reached = 0;
                for (boolean ok : arrived) if (ok) reached++;
                log("RESULT reached=" + reached + " rejected=" + failures + " unloadedSamples=" + unavailable + " groundedSamples=" + grounded);
                require(reached == row.length && failures == 0, "unexpected transient route rejection");
                log("PASS ticks=" + t);
                done = true;
            }
        } catch (Throwable issue) {
            done = true;
            log("FAIL t=" + t + " " + issue);
            issue.printStackTrace();
        }
    }
}
