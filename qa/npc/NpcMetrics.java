package dev.shootermode.survival.npc;

import dev.shootermode.survival.SurvivalEvents;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Test-only. Deliberately compiles against both the pinned Alpha77 and the feature checkout. */
@Mod.EventBusSubscriber(modid = "shootermode", value = Dist.CLIENT)
public final class NpcMetrics {
    static final String MODE = System.getProperty("npcqa.mode", "");
    static final int RUN = Integer.getInteger("npcqa.ticks", 2400);
    private static volatile int fps;
    private static long started;
    private static int t;
    private static boolean ended;
    private static final List<SurvivorNpc> crowd = new ArrayList<>();
    private static final List<Double> millis = new ArrayList<>();
    private static final List<Integer> frames = new ArrayList<>();

    static boolean disposable(MinecraftServer server) {
        if (MODE.isEmpty() || server.m_6982_() || !server.m_129792_()) return false;
        Path root = server.m_129843_(LevelResource.f_78182_).toAbsolutePath().normalize();
        Path profile = Path.of("").toAbsolutePath().normalize();
        return profile.getFileName().toString().startsWith("qa") && Files.isRegularFile(profile.resolve(".npc-qa"))
            && root.equals(profile.resolve("saves/NPC-QA")) && server.m_129783_().m_7328_() == 771941L
            && server.m_129910_().m_5462_().equals("NPC-QA");
    }

    static void log(String message) {
        System.out.println("NPC-QA " + MODE + " " + message);
    }

    @SubscribeEvent
    public static void onClient(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.END) fps = Minecraft.m_91087_().m_260875_();
    }

    @SubscribeEvent
    public static void onServer(TickEvent.ServerTickEvent event) {
        if (ended || !MODE.equals("metrics")) return;
        if (event.phase == TickEvent.Phase.START) {
            started = System.nanoTime();
            return;
        }
        MinecraftServer server = event.getServer();
        ServerLevel level = server.m_129783_();
        if (level.m_6907_().size() != 1) return;
        if (t == 0 && (!disposable(server) || RUN < 20 || RUN > 24000 || RUN % 20 != 0)) {
            log("FAIL guarded fixture or invalid duration");
            ended = true;
            return;
        }
        ServerPlayer player = level.m_6907_().get(0);
        ++t;
        if (t == 20) {
            if (!SurvivalEvents.activeIn(level)) throw new AssertionError("Survival must already be on");
            player.m_143403_(GameType.CREATIVE);
            player.m_8999_(level, 768.5, -60, 744.5, 0, 0);
        }
        if (t == 160) {
            for (int i = 0; i < 32; i++) {
                BlockPos pos = new BlockPos(749 + (i % 8) * 5, -60, 756 + 5 * (i / 8));
                SurvivorNpcTypes.Faction f = (i % 4 == 0) ? SurvivorNpcTypes.Faction.MILITARY : SurvivorNpcTypes.Faction.SURVIVOR;
                SurvivorNpc npc = SurvivorNpcTypes.spawnForFaction(level, pos, f, List.of(), null).orElseThrow();
                crowd.add(npc);
            }
            log("START entities=" + crowd.size() + " ticks=" + RUN);
        }
        if (t > 360 && t <= RUN + 360) {
            millis.add((System.nanoTime() - started) / 1000000.0);
            if (t % 20 == 0) frames.add(fps);
            if (t % 1200 == 0) log("PROGRESS tick=" + t + " fps=" + fps + " loaded=" + level.m_7726_().m_8482_());
        }
        if (t == RUN + 360) {
            double[] ms = millis.stream().mapToDouble(Double::doubleValue).sorted().toArray();
            int[] fs = frames.stream().mapToInt(Integer::intValue).sorted().toArray();
            long live = crowd.stream().filter(n -> n.m_6084_() && !n.m_213877_()).count();
            // Write after sampling, so evidence collection is outside the timed window.
            try (BufferedWriter out = Files.newBufferedWriter(Path.of("metrics-samples.csv"), StandardOpenOption.CREATE_NEW)) {
                out.write("tick,server_ms,client_fps\n");
                for (int i = 0; i < millis.size(); i++) {
                    out.write((i + 1) + "," + millis.get(i) + "," + ((i + 1) % 20 == 0 ? frames.get(i / 20) : "") + "\n");
                }
            } catch (IOException problem) {
                ended = true;
                log("FAIL samples: " + problem);
                return;
            }
            log(String.format(Locale.ROOT, "%s ticks=%d alive=%d ms_mean=%.3f ms_p50=%.3f ms_p95=%.3f ms_p99=%.3f ms_max=%.3f over50ms=%d fps_samples=%d fps_mean=%.2f fps_p50=%d fps_p05=%d",
                live == 32 && fs[0] > 0 ? "PASS" : "FAIL", ms.length, live, Arrays.stream(ms).average().orElseThrow(),
                ms[ms.length / 2], ms[ms.length * 95 / 100], ms[ms.length * 99 / 100], ms[ms.length - 1],
                Arrays.stream(ms).filter(n -> n > 50).count(), fs.length, Arrays.stream(fs).average().orElseThrow(),
                fs[fs.length / 2], fs[fs.length / 20]));
            ended = true;
        }
    }
}
