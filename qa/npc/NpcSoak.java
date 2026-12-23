package dev.shootermode.survival.npc;

import dev.shootermode.survival.NpcWaveFixture;
import dev.shootermode.survival.SurvivalEvents;
import dev.shootermode.survival.npc.SurvivorAgenda.Activity;
import dev.shootermode.survival.npc.SurvivorNpcTypes.Faction;
import dev.shootermode.survival.npc.SurvivorSatchel.Kind;
import java.io.File;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import static dev.shootermode.survival.npc.NpcMetrics.log;

/** Eight real parties over one full Minecraft day, with no autonomous food replenishment. */
@Mod.EventBusSubscriber(modid = "shootermode", value = Dist.CLIENT)
public final class NpcSoak {
    private static final int RUN = 24000;
    private static final int START = 180;
    private static final File CHECKPOINT = new File("soak-expected.nbt");
    private static final List<SurvivorNpc> npcs = new ArrayList<>();
    private static final EnumSet<Activity> activities = EnumSet.noneOf(Activity.class);
    private static final Activity[] last = new Activity[32];
    private static final int[] changes = new int[32];
    private static final int[] same = new int[32];
    private static final List<Double> ticks = new ArrayList<>();
    private static long now;
    private static int t, food, longest, minChunks = Integer.MAX_VALUE, maxChunks;
    private static boolean ended;

    @SubscribeEvent
    public static void onTick(TickEvent.ServerTickEvent event) {
        if (ended || !List.of("soak", "soakreload").contains(NpcMetrics.MODE)) return;
        if (event.phase == TickEvent.Phase.START) {
            now = System.nanoTime();
            return;
        }
        ServerLevel level = event.getServer().m_129783_();
        if (level.m_6907_().size() != 1) return;
        try {
            if (t == 0) require(NpcMetrics.disposable(event.getServer()) && SurvivalEvents.activeIn(level), "guard");
            ++t;
            if ("soakreload".equals(NpcMetrics.MODE)) {
                verifyRestart(level);
                return;
            }
            if (t == 20) {
                ServerPlayer player = level.m_6907_().get(0);
                player.m_143403_(GameType.CREATIVE);
                player.m_8999_(level, 768.5, -60, 768.5, 0, 0);
                event.getServer().m_129827_(Difficulty.NORMAL, true);
            }
            if (t == START) populate(level);
            int elapsed = t - START;
            if (elapsed < 1) return;
            if (elapsed == 8000 || elapsed == 16000) NpcWaveFixture.announce(level, npcs.get(0).routeHome(), 180);
            ticks.add((System.nanoTime() - now) / 1000000.0);
            if (elapsed % 20 == 0) sample(level, elapsed);
            if (elapsed == RUN) {
                require(activities.containsAll(List.of(Activity.EAT, Activity.REST, Activity.WALK, Activity.FOLLOW,
                    Activity.WAVE, Activity.LOOK, Activity.HOME)), "missing activity " + activities);
                for (int i = 0; i < npcs.size(); i++) require(changes[i] >= 10, "stagnation npc=" + i);
                require(npcs.stream().mapToInt(n -> n.agenda().assists).sum() > 0, "no assistance");
                require(npcs.stream().mapToInt(n -> n.agenda().visits).sum() > 100, "no exploration");
                require(npcs.stream().mapToInt(n -> n.agenda().alerts).sum() > 0, "no alert");
                double[] ms = ticks.stream().mapToDouble(Double::doubleValue).sorted().toArray();
                CompoundTag expected = new CompoundTag();
                for (int i = 0; i < npcs.size(); i++) {
                    SurvivorNpc npc = npcs.get(i);
                    npc.m_21557_(true);
                    expected.m_128365_("npc" + i, NpcProbe.snapshot(npc));
                }
                expected.m_128405_("food", food);
                NbtIo.m_128944_(expected, CHECKPOINT);
                event.getServer().m_195514_(true, true, true);
                log(String.format(Locale.ROOT, "PASS ticks=%d alive=%d parties=8 maxSameSeconds=%d loaded=%d..%d ms_p50=%.3f ms_p95=%.3f ms_p99=%.3f activities=%s",
                    elapsed, npcs.size(), longest, minChunks, maxChunks, ms[RUN / 2], ms[RUN * 95 / 100], ms[RUN * 99 / 100], activities));
                ended = true;
            }
        } catch (Throwable problem) {
            ended = true;
            log("FAIL t=" + t + " " + problem);
            problem.printStackTrace();
        }
    }

    private static void verifyRestart(ServerLevel level) throws Exception {
        if (t == 160) {
            CompoundTag expected = NbtIo.m_128937_(CHECKPOINT);
            food = expected.m_128451_("food");
            for (int i = 0; i < 32; i++) {
                CompoundTag saved = expected.m_128469_("npc" + i);
                if (!(level.m_8791_(saved.m_128342_("id")) instanceof SurvivorNpc npc)) throw new AssertionError("missing npc " + i);
                require(saved.equals(NpcProbe.snapshot(npc)), "restart mismatch " + i);
                npcs.add(npc);
            }
            log("OK 32 matching agendas with needs, equipment, supplies, progress and links after JVM restart");
            for (SurvivorNpc npc : npcs) npc.m_21557_(false);
        }
        if (t > 260 && t % 20 == 0) sample(level, t);
        if (t == 520) {
            require(activities.size() >= 3, "resumption " + activities);
            log("PASS resumed=32 parties=8 ticks=" + t + " activities=" + activities);
            ended = true;
        }
    }

    private static void populate(ServerLevel level) {
        for (int group = 0; group < 8; group++) {
            int dx = (group % 4) * 24 - 36;
            int dz = (group / 4) * 42 - 21;
            Faction faction = switch (group % 3) {
                case 0 -> Faction.SURVIVOR;
                case 1 -> Faction.MILITARY;
                default -> Faction.MARAUDER;
            };
            SurvivorNpc leader = null;
            for (int i = 0; i < 4; i++) {
                BlockPos pos = new BlockPos(768 + dx + 2 * (i % 2), -60, 768 + dz + 2 * (i / 2));
                SurvivorNpc npc = SurvivorNpcTypes.spawnForFaction(level, pos, i == 0 ? faction : Faction.MERCENARY, List.of(), null).orElseThrow();
                if (leader == null) leader = npc;
                else require(npc.tryJoinParty(leader), "contract " + group + "/" + i);
                npcs.add(npc);
                npc.agenda().hunger = i == 0 ? 100 : 600;
                npc.agenda().fatigue = 270 + group * 64;
                food += npc.agenda().pack.accept(new ItemStack(Items.f_42406_, i == 0 ? 6 : 1), 8);
            }
        }
        log("START parties=8 total=" + npcs.size() + " food=" + food);
    }

    private static void sample(ServerLevel level, int elapsed) {
        int meals = 0, held = 0, assists = 0, visits = 0, alerts = 0, failures = 0;
        for (int i = 0; i < npcs.size(); i++) {
            SurvivorNpc npc = npcs.get(i);
            SurvivorAgenda state = npc.agenda();
            require(npc.m_6084_() && !npc.m_213877_(), "lost npc=" + i);
            require(state.hunger >= 0 && state.hunger <= 1000 && state.fatigue >= 0 && state.fatigue <= 1000, "unbounded need");
            require(npc.currentPartySize() <= 4 && npc.hostile() == (i / 4 % 3 == 2), "changed faction " + i);
            if (i % 4 != 0) require(npc.companionOf(npcs.get(i - i % 4)), "lost ally " + i);
            activities.add(state.activity);
            if (last[i] != state.activity) {
                changes[i]++;
                last[i] = state.activity;
                same[i] = 0;
            }
            longest = Math.max(longest, ++same[i]);
            meals += state.meals;
            held += state.pack.count(Kind.FOOD);
            assists += state.assists;
            visits += state.visits;
            alerts += state.alerts;
            failures += state.failures;
        }
        require(meals + held == food, "ration imbalance");
        int chunks = level.m_7726_().m_8482_();
        minChunks = Math.min(minChunks, chunks);
        maxChunks = Math.max(maxChunks, chunks);
        if (elapsed % 1200 == 0) log("PROGRESS tick=" + elapsed + " meals=" + meals + " held=" + held
            + " assists=" + assists + " visits=" + visits + " alerts=" + alerts + " failures=" + failures + " loaded=" + chunks);
    }

    private static void require(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }
}
