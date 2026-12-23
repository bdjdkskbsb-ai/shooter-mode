package dev.shootermode.survival.npc;

import dev.shootermode.survival.NpcWaveFixture;
import dev.shootermode.survival.SurvivalEvents;
import dev.shootermode.survival.device.RadioBroadcasts;
import dev.shootermode.survival.npc.SurvivorAgenda.Activity;
import dev.shootermode.survival.npc.SurvivorAgenda.Purpose;
import dev.shootermode.survival.npc.SurvivorNpcTypes.Faction;
import dev.shootermode.survival.npc.SurvivorSatchel.Kind;
import java.io.File;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.alchemy.Potions;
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
import static dev.shootermode.survival.npc.NpcMetrics.log;

/** Real singleplayer, no external servers or personal saves. This class is absent from the build. */
@Mod.EventBusSubscriber(modid = "shootermode", value = Dist.CLIENT)
public final class NpcProbe {
    private static final File CHECKPOINT = new File("core-expected.nbt");
    private static final List<SurvivorNpc> sample = new ArrayList<>();
    private static final EnumSet<Activity> activities = EnumSet.noneOf(Activity.class);
    private static SurvivorNpc eater, leader, friend, camper, tired, explorer, obstacle, remote;
    private static BarrelBlockEntity stash, ordinary;
    private static ItemEntity personal;
    private static CompoundTag beforeUnload, afterReload, sleeping;
    private static int t, legacy, remoteTicks, checks;
    private static UUID watched;
    private static boolean ended;
    private static boolean absent;

    @SubscribeEvent
    public static void join(EntityJoinLevelEvent event) {
        if (!NpcMetrics.MODE.equals("core") || !event.loadedFromDisk() || !(event.getLevel() instanceof ServerLevel level)
            || !(event.getEntity() instanceof SurvivorNpc npc) || !NpcMetrics.disposable(level.m_7654_())) return;
        if (!npc.m_20240_(new CompoundTag()).m_128425_(SurvivorAgenda.KEY, 10)) legacy++;
        if (npc.m_20148_().equals(watched)) afterReload = snapshot(npc);
    }

    @SubscribeEvent
    public static void leave(EntityLeaveLevelEvent event) {
        if (event.getLevel() instanceof ServerLevel && event.getEntity() instanceof SurvivorNpc npc && npc.m_20148_().equals(watched)) {
            beforeUnload = snapshot(npc);
            log("UNLOAD " + npc.m_146911_() + " activity=" + npc.agenda().activity + " xp=" + npc.agenda().experience);
        }
    }

    static CompoundTag snapshot(SurvivorNpc npc) {
        CompoundTag tag = new CompoundTag();
        tag.m_128362_("id", npc.m_20148_());
        tag.m_128365_("life", npc.agenda().save());
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            tag.m_128365_(slot.name(), npc.m_6844_(slot).m_41739_(new CompoundTag()));
        }
        tag.m_128359_("faction", npc.faction().name());
        if (npc.getPersistentData().m_128403_("shootermode_survival_party_leader")) {
            tag.m_128362_("leader", npc.getPersistentData().m_128342_("shootermode_survival_party_leader"));
        }
        return tag;
    }

    @SubscribeEvent
    public static void tick(TickEvent.ServerTickEvent event) {
        if (ended || event.phase != TickEvent.Phase.END || !List.of("core", "reload").contains(NpcMetrics.MODE)) return;
        MinecraftServer server = event.getServer();
        ServerLevel level = server.m_129783_();
        if (level.m_6907_().size() != 1) return;
        if (t == 0 && !NpcMetrics.disposable(server)) {
            log("FAIL guarded fixture");
            ended = true;
            return;
        }
        try {
            t++;
            if (NpcMetrics.MODE.equals("reload")) {
                if (t == 100) {
                    CompoundTag expected = NbtIo.m_128937_(CHECKPOINT);
                    Entity entity = level.m_8791_(expected.m_128342_("id"));
                    if (!(entity instanceof SurvivorNpc npc)) throw new AssertionError("checkpoint entity absent");
                    check(snapshot(npc).equals(expected), "same UUID, faction, activity, pack, equipment and progress after JVM restart");
                    npc.m_21557_(false);
                    eater = npc;
                }
                if (t == 300) {
                    check(eater.m_6084_() && eater.routineReady() && eater.agenda().seconds < 18, "saved NPC resumes");
                    finish();
                }
            } else run(level, level.m_6907_().get(0));
        } catch (Throwable problem) {
            ended = true;
            log("FAIL tick=" + t + " " + problem);
            problem.printStackTrace();
        }
    }

    private static void run(ServerLevel level, ServerPlayer player) throws Exception {
        MinecraftServer server = level.m_7654_();
        if (t == 40) {
            check(SurvivalEvents.activeIn(level) && legacy >= 2, "loaded pre-feature .77 NPCs=" + legacy);
            player.m_143403_(GameType.CREATIVE);
            player.m_8999_(level, 768.5, -60, 768.5, 0, 0);
        }
        if (t == 180) {
            inventoryChecks();
            eater = spawn(level, -30, -22, Faction.SURVIVOR);
            eater.m_21153_(10);
            eater.agenda().hunger = 880;
            put(eater, new ItemStack(Items.f_42406_, 3));
            put(eater, PotionUtils.m_43549_(new ItemStack(Items.f_42589_), Potions.f_43623_));
            eater.m_8061_(EquipmentSlot.HEAD, new ItemStack(Items.f_42407_));
            put(eater, new ItemStack(Items.f_42468_));
            put(eater, new ItemStack(Items.f_42415_, 2));

            leader = spawn(level, 10, -26, Faction.MILITARY);
            friend = spawn(level, 12, -26, Faction.MERCENARY);
            check(friend.tryJoinParty(leader), "existing faction contract");
            put(leader, new ItemStack(Items.f_42406_, 4));
            friend.agenda().hunger = 900;
            leader.agenda().hunger = 100;
            friend.agenda().pause(6);
            camper = spawn(level, -30, 24, Faction.SURVIVOR);
            SurvivorNpc visitor = spawn(level, -27, 24, Faction.MERCENARY);
            check(visitor.tryJoinParty(camper), "second independent party");
            for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) {
                level.m_46597_(camper.m_20183_().m_7918_(x, 3, z), Blocks.f_50705_.m_49966_());
            }
            camper.agenda().fatigue = 550;
            camper.agenda().pause(50);
            tired = spawn(level, -1, 46, Faction.SURVIVOR);
            tired.agenda().hunger = 750;
            tired.agenda().fatigue = 920;
            put(tired, new ItemStack(Items.f_42405_, 3));
            explorer = spawn(level, 31, 24, Faction.SURVIVOR);
            explorer.agenda().hunger = 800;
            BlockPos stock = explorer.m_20183_().m_7918_(5, 0, 0);
            stash = barrel(level, stock);
            ordinary = barrel(level, explorer.m_20183_().m_7918_(-2, 0, 0));
            for (int[] d : new int[][]{{1,0},{0,1},{0,-1}}) {
                level.m_46597_(stock.m_7918_(d[0], 0, d[1]), Blocks.f_50050_.m_49966_().m_61124_(LeavesBlock.f_54419_, true));
            }
            check(RadioBroadcasts.registerStock(level, stock, true), "real tagged radio stock registered");
            personal = new ItemEntity(level, 799.5, -60, 794.5, new ItemStack(Items.f_42406_, 4));
            personal.m_32052_(player.m_20148_());
            personal.m_266426_(player.m_20148_());
            level.m_7967_(personal);

            obstacle = spawn(level, 41, -38, Faction.SURVIVOR);
            BlockPos blocked = obstacle.m_20183_().m_7918_(5, 0, 0);
            for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) {
                if (Math.max(Math.abs(x), Math.abs(z)) != 2) continue;
                for (int y = 0; y <= 3; y++) level.m_46597_(blocked.m_7918_(x, y, z), Blocks.f_50069_.m_49966_());
            }
            obstacle.agenda().plan(Purpose.EXPLORE, Activity.WALK, blocked, null, 8);
            BlockPos high = new BlockPos(768, 48, 768);
            level.m_46597_(high.m_7495_(), Blocks.f_50069_.m_49966_());
            remote = SurvivorNpcTypes.spawnForFaction(level, high, Faction.SURVIVOR, List.of(), null).orElseThrow();
            remote.agenda().hunger = 870;
            put(remote, new ItemStack(Items.f_42406_, 3));
            sleeping = snapshot(remote);
            remoteTicks = remote.f_19797_;
            log("START fixture NPC count=" + (sample.size() + 1));
        }
        if (t >= 180 && t <= 950) {
            for (SurvivorNpc npc : sample) activities.add(npc.agenda().activity);
            if (t % 200 == 0) log("PROGRESS tick=" + t + " " + sample.stream().map(n -> n.agenda().activity.toString()).toList());
        }
        if (t == 620) {
            check(eater.agenda().meals == 1 && eater.agenda().pack.count(Kind.FOOD) == 2 && eater.agenda().hunger < 560, "ate exactly one bread");
            check(eater.agenda().treatments == 1 && eater.agenda().pack.count(Kind.MEDICINE) == 0 && eater.m_21223_() == 14, "single potion healed 10 to 14");
            check(eater.m_6844_(EquipmentSlot.HEAD).m_150930_(Items.f_42468_) && eater.agenda().pack.count(Kind.ARMOR) == 1, "armor swapped without losing old piece");
            check(leader.agenda().assists == 1 && friend.agenda().meals == 1 && leader.agenda().pack.count(Kind.FOOD) == 3, "one real ration shared and consumed");
            check(leader.companionOf(friend) && !leader.companionOf(camper), "party membership boundaries");
            check(stash.m_8020_(0).m_41613_() == 3 && explorer.agenda().meals == 1, "searched and took one spare unit");
            check(ordinary.m_8020_(0).m_41613_() == 4 && personal.m_32055_().m_41613_() == 4 && personal.m_6084_(), "unmarked barrel and personal drop untouched");
            check(tired.agenda().meals == 1 && tired.agenda().pack.count(Kind.SUPPLY) == 0 && tired.agenda().fatigue < 500, "rest and three wheat to one meal");
            check(obstacle.agenda().failures >= 1 && obstacle.agenda().failures < 5 && obstacle.agenda().visits > 0, "bounded retry, resumed exploration");
            check(activities.contains(Activity.CAMP) && activities.contains(Activity.REST), "sheltered camp and rest observed");
            check(camper.agenda().camp != null && SurvivorCamp.shelter(level, camper.agenda().camp), "shelter retained by the group");
            check(snapshot(remote).equals(sleeping) && remote.f_19797_ > remoteTicks + 350 && level.m_143340_(remote.m_20183_()), "remote entity ticking, agenda and resources frozen");
            check(eater.agenda().visits >= 2 && eater.agenda().experience >= 2, "exploration progress");
            log("ACTIVITIES " + activities);
            server.m_129827_(Difficulty.NORMAL, true);
            NpcWaveFixture.announce(level, eater.m_20183_(), 350);
        }
        if (t == 700) {
            check(eater.agenda().activity == Activity.WAVE && eater.agenda().alerts == 1 && eater.agenda().lastWave > 0,
                "local event reaction and memory");
            check(explorer.agenda().alerts == 0, "no global event knowledge");
        }
        if (t == 820) {
            check(SurvivalEvents.waveThreatAt(level, eater.m_20183_()) && eater.agenda().activity != Activity.WAVE
                && eater.agenda().alerts == 1, "one notice then routine even while a long event continues");
            server.m_129827_(Difficulty.PEACEFUL, true);
            watched = eater.m_20148_();
            player.m_8999_(level, 1536.5, -60, 1536.5, 0, 0);
        }
        if (t > 820 && t < 1240 && level.m_8791_(watched) == null) absent = true;
        if (t == 1240) {
            check(absent && beforeUnload != null, "area unloaded for real");
            player.m_8999_(level, 768.5, -60, 768.5, 0, 0);
        }
        if (t == 1390) {
            check(afterReload != null && afterReload.equals(beforeUnload), "unloaded agenda, items and equipment restored exactly");
            eater = (SurvivorNpc)level.m_8791_(watched);
            if (eater == null) throw new AssertionError("subject missing on return");
            check(eater.agenda().pack.count(Kind.TREASURE) == 2 && eater.agenda().treatments == 1, "no duplicate after re-entry");
            eater.agenda().plan(Purpose.RETURN, Activity.HOME, eater.routeHome(), null, 18);
            eater.m_21557_(true); // Freeze only this checkpoint between the explicit save and clean exit.
            NbtIo.m_128944_(snapshot(eater), CHECKPOINT);
            server.m_195514_(true, true, true);
            finish();
        }
    }

    private static void inventoryChecks() {
        SurvivorSatchel pack = new SurvivorSatchel();
        ItemStack bread = new ItemStack(Items.f_42406_, 64);
        check(pack.accept(bread, 64) == 48 && bread.m_41613_() == 16 && pack.room(bread) == 0, "bounded six-slot satchel");
        SurvivorSatchel other = new SurvivorSatchel();
        other.read(pack.save());
        check(!pack.giveOne(other, Kind.FOOD) && pack.count(Kind.FOOD) == 48 && other.count(Kind.FOOD) == 48, "full receiver cannot duplicate or consume a donation");
        ItemStack invalid = new ItemStack(Items.f_42589_);
        check(SurvivorSatchel.kind(invalid) == Kind.NONE, "untagged potion rejected");
        CompoundTag bad = new CompoundTag();
        bad.m_128359_("activity", "REMOVED");
        bad.m_128405_("hunger", Integer.MAX_VALUE);
        bad.m_128405_("fatigue", -1);
        bad.m_128365_("pack", other.save());
        SurvivorAgenda recovered = SurvivorAgenda.read(bad, UUID.randomUUID());
        check(recovered.activity == Activity.PAUSE && recovered.hunger == 1000 && recovered.fatigue == 0
            && recovered.pack.count(Kind.FOOD) == 48, "recover malformed plan without losing items");
        BlockPos first = new BlockPos(4, 5, 6);
        BlockPos second = new BlockPos(8, 9, 10);
        recovered.camp = first;
        recovered.rest();
        check(recovered.camp.equals(first), "ordinary rest does not overwrite camp");
        recovered.target = first;
        recovered.fail();
        for (int i = 0; i < 10; i++) recovered.advance();
        recovered.target = second;
        recovered.fail();
        SurvivorAgenda revisited = SurvivorAgenda.read(recovered.save(), UUID.randomUUID());
        check(revisited.avoids(first) && revisited.avoids(second), "two blocked sources survive a save");
        for (int i = 0; i < 50; i++) revisited.advance();
        check(!revisited.avoids(first) && revisited.avoids(second), "sources retry independently");
    }

    private static SurvivorNpc spawn(ServerLevel level, int x, int z, Faction faction) {
        SurvivorNpc npc = SurvivorNpcTypes.spawnForFaction(level, new BlockPos(768 + x, -60, 768 + z), faction, List.of(), null).orElseThrow();
        sample.add(npc);
        return npc;
    }

    private static void put(SurvivorNpc npc, ItemStack stack) {
        int amount = stack.m_41613_();
        if (npc.agenda().pack.accept(stack, amount) != amount || !stack.m_41619_()) throw new AssertionError("test item transfer");
    }

    private static BarrelBlockEntity barrel(ServerLevel level, BlockPos pos) {
        level.m_46597_(pos, Blocks.f_50618_.m_49966_());
        BarrelBlockEntity barrel = (BarrelBlockEntity)level.m_7702_(pos);
        barrel.m_6836_(0, new ItemStack(Items.f_42406_, 4));
        return barrel;
    }

    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
        checks++;
        log("OK " + message);
    }

    private static void finish() {
        ended = true;
        log("PASS checks=" + checks + " ticks=" + t);
    }
}
