package dev.shootermode.survival.npc;

import dev.shootermode.survival.SurvivalEvents;
import dev.shootermode.survival.npc.SurvivorNpcTypes.Faction;
import dev.shootermode.survival.npc.SurvivorSatchel.Kind;
import java.io.File;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import static dev.shootermode.survival.npc.NpcField.*;
import static dev.shootermode.survival.npc.NpcMetrics.log;

/** A loaded satchel and worn equipment must survive a real unload and restart without NoAI. */
@Mod.EventBusSubscriber(modid = "shootermode", value = Dist.CLIENT)
public final class NpcCarry {
    private static final boolean RELOAD = "carryreload".equals(NpcMetrics.MODE);
    private static final File CHECKPOINT = new File("carry-expected.nbt");
    private static final Map<UUID, Integer> indexes = new LinkedHashMap<>();
    private static final CompoundTag actual = new CompoundTag();
    private static final int ACTIVE = 6000;
    private static CompoundTag expected;
    private static boolean done, away;
    private static int t, food, visits;

    @SubscribeEvent
    public static void leave(EntityLeaveLevelEvent event) {
        if (!done && away && event.getLevel() instanceof ServerLevel && event.getEntity() instanceof SurvivorNpc npc) record(npc);
    }

    @SubscribeEvent
    public static void join(EntityJoinLevelEvent event) {
        if (!done && RELOAD && event.loadedFromDisk() && event.getLevel() instanceof ServerLevel
            && event.getEntity() instanceof SurvivorNpc npc) record(npc);
    }

    private static void record(SurvivorNpc npc) {
        Integer index = indexes.get(npc.m_20148_());
        if (index != null) actual.m_128365_("npc" + index, NpcProbe.snapshot(npc));
    }

    @SubscribeEvent
    public static void tick(TickEvent.ServerTickEvent event) {
        if (done || event.phase != TickEvent.Phase.END || !RELOAD && !"carry".equals(NpcMetrics.MODE)) return;
        ServerLevel level = event.getServer().m_129783_();
        if (level.m_6907_().size() != 1) return;
        try {
            if (t == 0) require(NpcMetrics.disposable(event.getServer()) && SurvivalEvents.activeIn(level), "guard");
            t++;
            ServerPlayer player = level.m_6907_().get(0);
            if (RELOAD) restore(level, player);
            else run(level, player);
        } catch (Throwable issue) {
            done = true;
            log("FAIL tick=" + t + " " + issue);
            issue.printStackTrace();
        }
    }

    private static void run(ServerLevel level, ServerPlayer player) throws Exception {
        if (t == 20) {
            player.m_143403_(GameType.CREATIVE);
            player.m_8999_(level, 768.5, -60, 768.5, 0, 0);
        }
        if (t == 180) {
            for (int i = 0; i < 4; i++) {
                int x = i % 2 == 0 ? -23 : 23, z = i < 2 ? -22 : 22;
                SurvivorNpc host = spawn(level, at(x, z), Faction.SURVIVOR);
                SurvivorNpc guest = spawn(level, at(x + 2, z), Faction.MERCENARY);
                require(guest.tryJoinParty(host), "join");
                for (SurvivorNpc npc : new SurvivorNpc[]{host, guest}) {
                    int index = indexes.size();
                    indexes.put(npc.m_20148_(), index);
                    npc.agenda().hunger = npc == host ? 820 : 260;
                    npc.agenda().fatigue = 410 + 45 * index;
                    npc.agenda().pause(2);
                    npc.m_8061_(EquipmentSlot.HEAD, new ItemStack(Items.f_42407_));
                    offer(npc, new ItemStack(Items.f_42468_));
                    offer(npc, new ItemStack(Items.f_42406_, 5));
                    offer(npc, new ItemStack(Items.f_42415_, 2).m_41714_(Component.m_237113_("Группа " + i + " / " + index)));
                    offer(npc, new ItemStack(Items.f_42413_, 4));
                }
            }
            log("START parties=4 npc=8 bread=40 namedDiamonds=16 coal=32 oldCaps=8 helmets=8");
        }
        int elapsed = t - 180;
        if (elapsed >= 100 && elapsed <= ACTIVE && elapsed % 20 == 0) {
            sample(level);
            if (elapsed % 1200 == 0) log("PROGRESS tick=" + elapsed + " bread=" + food + " visits=" + visits);
        }
        if (elapsed == ACTIVE) {
            require(food > 0 && food < 40 && visits > 8, "no restock or movement");
            away = true;
            player.m_8999_(level, 1536.5, -60, 1536.5, 0, 0);
        }
        if (elapsed == ACTIVE + 440) {
            for (var entry : indexes.entrySet()) {
                require(level.m_8791_(entry.getKey()) == null && actual.m_128425_("npc" + entry.getValue(), 10), "unload");
            }
            NbtIo.m_128944_(actual, CHECKPOINT);
            level.m_7654_().m_195514_(true, true, true);
            log("PASS active=" + ACTIVE + " unloaded=8 noAI=false lastBread=" + food + " visits=" + visits);
            done = true;
        }
    }

    private static void restore(ServerLevel level, ServerPlayer player) throws Exception {
        if (t == 40) {
            expected = NbtIo.m_128937_(CHECKPOINT);
            for (int i = 0; i < 8; i++) {
                UUID id = expected.m_128469_("npc" + i).m_128342_("id");
                require(level.m_8791_(id) == null, "NPC was not distant at restart");
                indexes.put(id, i);
            }
            player.m_8999_(level, 768.5, -60, 768.5, 0, 0);
        }
        if (t == 200) {
            require(expected.equals(actual), "reload changed a UUID, agenda, stack tag, equipment, faction or party");
            sample(level);
            log("OK exact disk snapshots=8 namedStacks=8 armorSwaps=8 parties=4");
        }
        if (t == 540) {
            int old = visits;
            sample(level);
            require(visits > old, "movement did not resume");
            log("PASS ticks=" + t + " visits=" + visits + " bread=" + food + " equipped=8 spareCaps=8 diamonds=16 coal=32");
            done = true;
        }
    }

    private static void sample(ServerLevel level) {
        int meals = 0;
        food = visits = 0;
        SurvivorNpc host = null;
        for (var entry : indexes.entrySet()) {
            SurvivorNpc npc = (SurvivorNpc) level.m_8791_(entry.getKey());
            require(npc != null && npc.m_6084_() && !npc.m_213877_(), "lost NPC");
            if (entry.getValue() % 2 == 0) host = npc;
            else require(npc.companionOf(host), "lost party");
            SurvivorAgenda state = npc.agenda();
            require(state.pack.count(Kind.TREASURE) == 2 && state.pack.count(Kind.SUPPLY) == 4, "inventory drift");
            require(state.pack.count(Kind.ARMOR) == 1 && npc.m_6844_(EquipmentSlot.HEAD).m_150930_(Items.f_42468_), "equipment");
            meals += state.meals;
            food += state.pack.count(Kind.FOOD);
            visits += state.visits;
        }
        require(meals + food == 40, "food imbalance");
    }
}
