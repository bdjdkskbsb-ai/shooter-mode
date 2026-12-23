package dev.shootermode.survival.npc;

import dev.shootermode.survival.SurvivalEvents;
import dev.shootermode.survival.npc.SurvivorAgenda.Activity;
import dev.shootermode.survival.npc.SurvivorNpcTypes.Faction;
import dev.shootermode.survival.npc.SurvivorSatchel.Kind;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import static dev.shootermode.survival.npc.NpcMetrics.log;

/** Compare two sources at the same distance, an independent party, and the inactive mode. */
@Mod.EventBusSubscriber(modid = "shootermode", value = Dist.CLIENT)
public final class NpcField {
    private static final boolean OUTSIDE = "outside".equals(NpcMetrics.MODE);
    private static int t;
    private static boolean done;
    private static SurvivorNpc host, guest, novice, expert;
    private static ItemEntity close, far, wall, personal;
    private static CompoundTag before;

    @SubscribeEvent
    public static void tick(TickEvent.ServerTickEvent event) {
        if (done || event.phase != TickEvent.Phase.END || !OUTSIDE && !"field".equals(NpcMetrics.MODE)) return;
        ServerLevel level = event.getServer().m_129783_();
        if (level.m_6907_().size() != 1) return;
        try {
            if (t == 0) require(NpcMetrics.disposable(event.getServer()) && SurvivalEvents.activeIn(level) != OUTSIDE, "guard");
            t++;
            ServerPlayer player = level.m_6907_().get(0);
            if (t == 20) {
                player.m_143403_(GameType.CREATIVE);
                player.m_8999_(level, 768.5, -60, 768.5, 0, 0);
            }
            if (OUTSIDE) inactive(level);
            else exercise(level, player);
        } catch (Throwable issue) {
            done = true;
            log("FAIL t=" + t + " " + issue);
            issue.printStackTrace();
        }
    }

    private static void inactive(ServerLevel level) {
        if (t == 180) {
            BlockPos p = at(4, 4);
            host = SurvivorNpcTypes.PEACEFUL.get().m_20615_(level);
            host.m_7678_(772.5, -60, 772.5, 0, 0);
            host.setEncounterHome(p);
            host.getPersistentData().m_128379_("shootermode_route_return", true);
            host.m_21530_();
            require(level.m_7967_(host), "add without Survival");
            require(host.agenda().activity == Activity.HOME && p.equals(host.agenda().target), "legacy route hint");
            host.agenda().hunger = 960;
            offer(host, new ItemStack(Items.f_42406_, 3));
            before = NpcProbe.snapshot(host);
            personal = drop(level, p.m_7918_(2, 0, 0), new ItemStack(Items.f_42406_, 2), null);
            log("START active=false old home hint imported");
        }
        if (t == 600) {
            require(!SurvivalEvents.activeIn(level) && !host.routineReady() && host.f_19797_ > 400, "inactive ticking");
            require(before.equals(NpcProbe.snapshot(host)) && !personal.getPersistentData().m_128441_("shootermode_npc_salvage")
                && personal.m_32055_().m_41613_() == 2 && personal.m_6084_(), "outside changed");
            log("PASS ticks=" + t + " entityTicks=" + host.f_19797_ + " agendaStable=true markedDrops=0");
            done = true;
        }
    }

    private static void exercise(ServerLevel level, ServerPlayer player) {
        if (t == 180) {
            host = spawn(level, at(-30, -17), Faction.SURVIVOR);
            guest = spawn(level, at(-28, -17), Faction.MERCENARY);
            offer(host, new ItemStack(Items.f_42406_, 4));
            offer(host, PotionUtils.m_43549_(new ItemStack(Items.f_42589_), Potions.f_43623_));
            guest.m_21153_(10);
            guest.agenda().hunger = 810;

            novice = spawn(level, at(21, -25), Faction.SURVIVOR);
            expert = spawn(level, at(21, 25), Faction.SURVIVOR);
            expert.agenda().reward(20);
            expert.m_8061_(EquipmentSlot.HEAD, new ItemStack(Items.f_42407_).m_41714_(Component.m_237113_("Дом")));
            offer(expert, new ItemStack(Items.f_42468_));
            close = drop(level, at(21, -14), new ItemStack(Items.f_42415_, 2), null);
            far = drop(level, at(21, 36), new ItemStack(Items.f_42415_, 2), null);
            personal = drop(level, at(18, 25), new ItemStack(Items.f_42406_, 3), player);
            wall = drop(level, at(28, 25), new ItemStack(Items.f_42415_, 4), null);
            for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) {
                if (Math.max(Math.abs(x), Math.abs(z)) != 2) continue;
                for (int y = 0; y <= 3; y++) level.m_46597_(at(28 + x, 25 + z).m_6630_(y), Blocks.f_50069_.m_49966_());
            }
            log("START two independent observers at 11 blocks, one occluded item, a private drop and an unbound pair");
        }
        if (t == 360) {
            require(host.companionOf(guest) && guest.partyLeader() == host, "automatic contact");
            require(close.m_6084_() && far.m_6084_() && expert.agenda().pack.count(Kind.TREASURE) == 0, "early pickup");
            log("OK formed a party without tryJoinParty, grace period held");
        }
        if (t == 780) {
            require(close.m_6084_() && novice.agenda().pack.count(Kind.TREASURE) == 0
                && far.m_213877_() && expert.agenda().pack.count(Kind.TREASURE) == 2, "experience range");
            require(expert.m_6844_(EquipmentSlot.HEAD).m_41788_() && expert.m_6844_(EquipmentSlot.HEAD).m_150930_(Items.f_42407_)
                && expert.agenda().pack.count(Kind.ARMOR) == 1, "named armor replaced");
            log("OK only the experienced NPC reached the visible pile, named equipment retained");
        }
        if (t == 1080) {
            require(host.companionOf(guest) && host.agenda().assists == 2 && guest.agenda().meals == 1
                && host.agenda().pack.count(Kind.FOOD) + guest.agenda().pack.count(Kind.FOOD) == 3, "food conservation");
            require(guest.m_21223_() == 14 && guest.agenda().treatments == 1
                && host.agenda().pack.count(Kind.MEDICINE) + guest.agenda().pack.count(Kind.MEDICINE) == 0, "medicine conservation");
            int bottles = level.m_45976_(ItemEntity.class, new AABB(at(-30, -17)).m_82400_(22)).stream()
                .filter(entity -> entity.m_32055_().m_150930_(Items.f_42590_)).mapToInt(entity -> entity.m_32055_().m_41613_()).sum();
            require(bottles == 1, "bottles=" + bottles);
            require(wall.m_6084_() && wall.m_32055_().m_41613_() == 4 && personal.m_6084_()
                && personal.m_32055_().m_41613_() == 3, "occlusion or owner ignored");
            log("PASS ticks=" + t + " assists=2 meals=1 held=3 potions=0 bottles=1 health=14 protected=3 occluded=4");
            done = true;
        }
    }

    static BlockPos at(int x, int z) { return new BlockPos(768 + x, -60, 768 + z); }

    static SurvivorNpc spawn(ServerLevel level, BlockPos p, Faction f) {
        SurvivorNpc npc = SurvivorNpcTypes.spawnForFaction(level, p, f, List.of(), null).orElseThrow();
        npc.agenda().hunger = 120;
        npc.agenda().fatigue = 140;
        npc.agenda().pause(54);
        return npc;
    }

    static void offer(SurvivorNpc npc, ItemStack stack) {
        int amount = stack.m_41613_();
        require(npc.agenda().pack.accept(stack, amount) == amount, "fixture transfer");
    }

    private static ItemEntity drop(ServerLevel level, BlockPos p, ItemStack stack, ServerPlayer owner) {
        ItemEntity item = new ItemEntity(level, p.m_123341_() + .5, p.m_123342_(), p.m_123343_() + .5, stack, 0, 0, 0);
        if (owner != null) {
            item.m_32052_(owner.m_20148_());
            item.m_266426_(owner.m_20148_());
        }
        MinecraftForge.EVENT_BUS.post(new LivingDropsEvent(EntityType.f_20555_.m_20615_(level), level.m_269111_().m_269264_(),
            new ArrayList<>(List.of(item)), 0, false));
        require(level.m_7967_(item), "fixture item");
        return item;
    }

    static void require(boolean predicate, String text) {
        if (!predicate) throw new AssertionError(text);
    }
}
