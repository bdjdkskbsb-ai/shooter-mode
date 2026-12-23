package dev.shootermode.survival.npc;

import com.google.gson.JsonObject;
import dev.shootermode.survival.SurvivalEvents;
import dev.shootermode.survival.npc.SurvivorSatchel.Kind;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import static dev.shootermode.survival.npc.NpcMetrics.log;

/** Exercise the real networked NPC dialogue, a quest hand-in and protected world drops. */
@Mod.EventBusSubscriber(modid = "shootermode", value = Dist.CLIENT)
public final class NpcInteraction {
    private static volatile int pending;
    private static volatile int npcId;
    private static volatile boolean ended;
    private static SurvivorNpc speaker, scavenger;
    private static BlockPos stand;
    private static ItemEntity drop;
    private static JsonObject replay;
    private static int t;

    @SubscribeEvent
    public static void onClient(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || pending == 0 || ended) return;
        Minecraft game = Minecraft.m_91087_();
        int action = pending;
        if (game.f_91074_ == null || game.f_91073_ == null || game.f_91072_ == null) return;
        if (action == -1) {
            Entity npc = game.f_91073_.m_6815_(npcId);
            if (!(npc instanceof SurvivorNpc) || game.f_91080_ != null) return;
            pending = 0;
            game.f_91072_.m_105226_(game.f_91074_, npc, InteractionHand.MAIN_HAND);
        } else {
            if (game.f_91080_ == null || !game.f_91080_.getClass().getSimpleName().equals("NpcDialogueScreen")) return;
            pending = 0;
            game.f_91080_.m_7933_(action, 0, 0);
        }
        log("CLIENT action=" + action);
    }

    @SubscribeEvent
    public static void onServer(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || ended || !"interaction".equals(NpcMetrics.MODE)) return;
        ServerLevel level = event.getServer().m_129783_();
        if (level.m_6907_().size() != 1) return;
        try {
            if (t == 0) require(NpcMetrics.disposable(event.getServer()) && SurvivalEvents.activeIn(level), "guard");
            run(level, level.m_6907_().get(0));
        } catch (Throwable problem) {
            ended = true;
            log("FAIL tick=" + t + " " + problem);
            problem.printStackTrace();
        }
    }

    private static void run(ServerLevel level, ServerPlayer player) {
        ++t;
        if (t == 20) {
            player.m_143403_(GameType.CREATIVE);
            player.m_8999_(level, 768.5, -60, 768.5, 0, 0);
        }
        if (t == 180) {
            player.m_143403_(GameType.SURVIVAL);
            player.m_150109_().m_36054_(new ItemStack(Items.f_42405_, 6));
            speaker = npc(level, 768, 771);
            speaker.agenda().pause(3);
            stand = speaker.m_20183_();
            npcId = speaker.m_19879_();
            scavenger = npc(level, 805, 777);
            scavenger.agenda().hunger = 800;
            scavenger.agenda().pause(45);
            level.m_46469_().m_46170_(GameRules.f_46132_).m_46246_(false, level.m_7654_());
            drop = new ItemEntity(level, 809.5, -60, 777.5, new ItemStack(Items.f_42406_, 2), 0, 0, 0);
            MinecraftForge.EVENT_BUS.post(new LivingDropsEvent(EntityType.f_20555_.m_20615_(level), level.m_269111_().m_269264_(),
                new ArrayList<>(List.of(drop)), 0, false));
            level.m_7967_(drop);
        }
        if (t == 200) pending = -1;
        if (t == 250) choose(player, "talk", 49);
        if (t == 310) choose(player, "work", 50);
        if (t == 360) choose(player, "accept", 49);
        if (t == 410) {
            choose(player, "work", 50);
            require(drop.m_6084_() && drop.m_32055_().m_41613_() == 2 && scavenger.agenda().meals == 0, "mobGriefing=false");
            log("OK mobGriefing=false protects unclaimed drops");
            level.m_46469_().m_46170_(GameRules.f_46132_).m_46246_(true, level.m_7654_());
        }
        if (t == 460) {
            SurvivorDialogue.Session session = SurvivorDialogue.OPEN.get(player);
            replay = new JsonObject();
            replay.addProperty("ticket", session.ticket());
            replay.addProperty("action", "deliver");
            choose(player, "deliver", 49);
        }
        if (t == 510) {
            require(stand.equals(speaker.m_20183_()) && speaker.agenda().visits == 0, "dialogue movement");
            log("OK held position throughout dialogue");
            SurvivorDialogue.receive(player, replay);
            require(player.m_150109_().m_18947_(Items.f_42405_) == 0 && speaker.agenda().pack.count(Kind.SUPPLY) == 6
                && speaker.agenda().deliveries == 1, "quest conservation and stale ticket");
            log("OK six actual wheat transferred once, replay ignored");
            pending = 256;
        }
        if (t == 790) {
            require(SurvivorDialogue.OPEN.get(player) == null && !stand.equals(speaker.m_20183_()), "resumed after dialogue");
            require(drop.m_213877_() && scavenger.agenda().pack.count(Kind.FOOD) == 1 && scavenger.agenda().meals == 1, "salvage and consumption");
            log("OK resumed and consumed a tagged spare after the grace period");
            log("PASS ticks=" + t);
            ended = true;
        }
    }

    private static void choose(ServerPlayer player, String id, int key) {
        SurvivorDialogue.Session session = SurvivorDialogue.OPEN.get(player);
        require(session != null && session.npc().equals(speaker.m_20148_()) && session.allowed().get(key - 49).equals(id), "dialogue choice " + id);
        pending = key;
    }

    private static SurvivorNpc npc(ServerLevel level, int x, int z) {
        return SurvivorNpcTypes.spawnForFaction(level, new BlockPos(x, -60, z), SurvivorNpcTypes.Faction.SURVIVOR, List.of(), null).orElseThrow();
    }

    private static void require(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }
}
