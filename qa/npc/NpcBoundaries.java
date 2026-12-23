package dev.shootermode.survival.npc;

import dev.shootermode.survival.SurvivalEvents;
import dev.shootermode.survival.device.RadioBroadcasts;
import dev.shootermode.survival.npc.SurvivorAgenda.Activity;
import dev.shootermode.survival.npc.SurvivorAgenda.Purpose;
import dev.shootermode.survival.npc.SurvivorNpcTypes.Faction;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import static dev.shootermode.survival.npc.NpcField.*;
import static dev.shootermode.survival.npc.NpcMetrics.log;

/** Exercise real paths and an actual unload. No NoAI, artificial clock or simulated chunk objects. */
@Mod.EventBusSubscriber(modid = "shootermode", value = Dist.CLIENT)
public final class NpcBoundaries {
    private static final BlockPos FIRST = at(-17, 0), SECOND = at(-33, 0), CAMP = at(31, 0), STOCK = at(-25, 4);
    private static SurvivorNpc walker, camper, remote;
    private static UUID walkerId, camperId;
    private static CompoundTag frozen, before, after, restBefore, restAfter;
    private static boolean done, absent;
    private static int t, firstExpired, secondExpired, initialTicks;

    @SubscribeEvent
    public static void leave(EntityLeaveLevelEvent event) {
        if (done || walkerId == null || !(event.getLevel() instanceof ServerLevel) || !(event.getEntity() instanceof SurvivorNpc n)) return;
        if (walkerId.equals(n.m_20148_())) before = NpcProbe.snapshot(n);
        if (camperId.equals(n.m_20148_())) restBefore = NpcProbe.snapshot(n);
    }

    @SubscribeEvent
    public static void join(EntityJoinLevelEvent event) {
        if (done || walkerId == null || !event.loadedFromDisk() || !(event.getLevel() instanceof ServerLevel)
            || !(event.getEntity() instanceof SurvivorNpc n)) return;
        if (walkerId.equals(n.m_20148_())) after = NpcProbe.snapshot(n);
        if (camperId.equals(n.m_20148_())) restAfter = NpcProbe.snapshot(n);
    }

    @SubscribeEvent
    public static void tick(TickEvent.ServerTickEvent event) {
        if (done || event.phase != TickEvent.Phase.END || !"boundaries".equals(NpcMetrics.MODE)) return;
        ServerLevel level = event.getServer().m_129783_();
        if (level.m_6907_().size() != 1) return;
        try {
            if (t == 0) require(NpcMetrics.disposable(event.getServer()) && SurvivalEvents.activeIn(level), "guard");
            t++;
            run(level, level.m_6907_().get(0));
        } catch (Throwable issue) {
            done = true;
            log("FAIL t=" + t + " " + issue);
            issue.printStackTrace();
        }
    }

    private static void run(ServerLevel level, ServerPlayer player) {
        if (t == 20) {
            player.m_143403_(GameType.CREATIVE);
            player.m_8999_(level, 768.5, -60, 768.5, 0, 0);
        }
        if (t == 180) {
            for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) {
                level.m_46597_(CAMP.m_7918_(x, 3, z), Blocks.f_50705_.m_49966_());
                if (Math.max(Math.abs(x), Math.abs(z)) != 2) continue;
                for (int y = 0; y < 4; y++) {
                    level.m_46597_(FIRST.m_7918_(x, y, z), Blocks.f_50069_.m_49966_());
                    level.m_46597_(SECOND.m_7918_(x, y, z), Blocks.f_50069_.m_49966_());
                }
            }
            walker = spawn(level, at(-25, 0), Faction.SURVIVOR);
            walker.agenda().delay = 40;
            camper = spawn(level, at(25, 0), Faction.SURVIVOR);
            BlockPos high = new BlockPos(768, 48, 768);
            level.m_46597_(high.m_7495_(), Blocks.f_50069_.m_49966_());
            remote = spawn(level, high, Faction.SURVIVOR);
            remote.agenda().hunger = 870;
            offer(remote, new ItemStack(Items.f_42406_, 3));
            frozen = NpcProbe.snapshot(remote);
            initialTicks = remote.f_19797_;
            level.m_46597_(STOCK, Blocks.f_50618_.m_49966_());
            BarrelBlockEntity stock = (BarrelBlockEntity) level.m_7702_(STOCK);
            stock.m_6836_(0, new ItemStack(Items.f_42406_, 4));
            for (int[] d : new int[][]{{1,0},{-1,0},{0,1}}) {
                level.m_46597_(STOCK.m_7918_(d[0], 0, d[1]), Blocks.f_50050_.m_49966_().m_61124_(LeavesBlock.f_54419_, true));
            }
            require(RadioBroadcasts.registerStock(level, STOCK, true), "register");
            require(SurvivorCamp.shelter(level, CAMP) && SurvivorSupplies.loaded(level, FIRST)
                && SurvivorSupplies.loaded(level, SECOND), "test locations must be loaded");
            walker.agenda().plan(Purpose.EXPLORE, Activity.WALK, FIRST, null, 7);
            camper.agenda().plan(Purpose.EXPLORE, Activity.WALK, CAMP, null, 10);
            player.m_8999_(level, 743.5, -60, 770.5, 0, 0);
            log("START two stone enclosures, roof, open-air rest, private cache and a distant loaded NPC");
        }
        if (t == 230) {
            BarrelBlockEntity stock = (BarrelBlockEntity) level.m_7702_(STOCK);
            require(player.m_5893_(stock).isPresent(), "open real container");
        }
        if (t == 270) {
            player.m_6915_();
            player.m_8999_(level, 768.5, -60, 768.5, 0, 0);
            require(level.m_7702_(STOCK).getPersistentData().m_128471_("shootermode_npc_reserved"), "open not remembered");
        }
        // The walk starts on the spawn tick, just as the player moves to the stock.
        if (t >= 180 && t < 360 && t % 60 == 0) {
            log("PROGRESS tick=" + t + " shelter=" + camper.agenda().camp + " position=" + camper.m_20183_()
                + " routine=" + camper.agenda().activity + " failures=" + camper.agenda().failures);
        }
        if (t == 360) {
            require(walker.agenda().avoids(FIRST) && !walker.agenda().avoids(SECOND), "first rejection");
            walker.agenda().plan(Purpose.EXPLORE, Activity.WALK, SECOND, null, 7);
            require(CAMP.equals(camper.agenda().camp) && SurvivorCamp.shelter(level, CAMP), "discover roof");
            camper.m_21573_().m_26573_();
            camper.m_6021_(793.5, -60, 768.5);
            camper.agenda().fatigue = 940;
            camper.agenda().hunger = 850;
            offer(camper, new ItemStack(Items.f_42405_, 3));
            camper.agenda().plan(Purpose.RECOVER, Activity.REST, at(25, 0), null, 22);
            require(!SurvivorCamp.shelter(level, at(25, 0)), "expected open air");
            log("OK old position blocked, roof discovered, moved into the open");
        }
        if (t == 570) {
            require(walker.agenda().avoids(FIRST) && walker.agenda().avoids(SECOND), "separate exclusions");
            require(CAMP.equals(camper.agenda().camp) && camper.agenda().fatigue < 940 && camper.agenda().meals == 1, "retained camp, baked and ate");
            require(remote.f_19797_ - initialTicks >= 350 && frozen.equals(NpcProbe.snapshot(remote)), "remote agenda must be frozen");
            require(((BarrelBlockEntity)level.m_7702_(STOCK)).m_8020_(0).m_41613_() == 4, "protected stock");
            walkerId = walker.m_20148_();
            camperId = camper.m_20148_();
            player.m_8999_(level, 1536.5, -60, 1536.5, 0, 0);
            log("OK remembered both exclusions and the roof, one meal, private barrel intact, remote frozen");
        }
        if (t > 570 && t < 1000 && level.m_8791_(walkerId) == null && level.m_8791_(camperId) == null) absent = true;
        if (t == 1000) {
            require(absent && before != null && restBefore != null, "physical unload");
            player.m_8999_(level, 768.5, -60, 768.5, 0, 0);
        }
        if (t == 1150) {
            require(before.equals(after) && restBefore.equals(restAfter), "unload / disk / reload");
            walker = (SurvivorNpc)level.m_8791_(walkerId);
            camper = (SurvivorNpc)level.m_8791_(camperId);
            require(walker.agenda().avoids(FIRST) && walker.agenda().avoids(SECOND) && CAMP.equals(camper.agenda().camp), "disk memory");
            log("OK disk snapshots equal, both timers and shelter present");
        }
        if (t >= 1150) {
            if (firstExpired == 0 && !walker.agenda().avoids(FIRST)) {
                firstExpired = t;
                require(walker.agenda().avoids(SECOND), "timers coalesced");
            }
            if (secondExpired == 0 && !walker.agenda().avoids(SECOND)) secondExpired = t;
        }
        if (t == 2600) {
            require(firstExpired > 1150 && secondExpired > firstExpired + 80, "independent timeout");
            require(camper.agenda().visits >= 2 && walker.agenda().visits >= 2, "resumed exploration");
            require(((BarrelBlockEntity)level.m_7702_(STOCK)).m_8020_(0).m_41613_() == 4, "private cache after reload");
            log("PASS ticks=" + t + " first=" + firstExpired + " second=" + secondExpired + " visits=" + walker.agenda().visits
                + "," + camper.agenda().visits + " stock=4");
            done = true;
        }
    }
}
