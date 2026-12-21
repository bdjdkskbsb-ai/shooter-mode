package dev.shootermode.client;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap.Types;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.MapColor.Brightness;

public final class MapCache {
    private static final Map<Long, MapCache.Chunk> CHUNKS = new HashMap<>();
    private static String dimension = "";

    private MapCache() {
    }

    public static void clear() {
        CHUNKS.clear();
        dimension = "";
    }

    public static int color(int i, int j) {
        MapCache.Chunk chunk = CHUNKS.get(ChunkPos.m_45589_(i >> 4, j >> 4));
        return chunk == null ? 0 : chunk.colors[(j & 15) * 16 + (i & 15)];
    }

    public static void tick(Minecraft minecraft) {
        ClientLevel clientLevel = minecraft.f_91073_;
        LocalPlayer localPlayer = minecraft.f_91074_;
        if (clientLevel != null && localPlayer != null) {
            String string = clientLevel.m_46472_().m_135782_().toString();
            if (!string.equals(dimension)) {
                CHUNKS.clear();
                dimension = string;
            }

            int i = localPlayer.m_20183_().m_123341_() >> 4;
            int j = localPlayer.m_20183_().m_123343_() >> 4;
            int k = Math.min(16, Math.max(4, minecraft.f_91066_.m_193772_()));
            long l = System.currentTimeMillis();
            int m = 3;

            for (int n = 0; n <= k && m > 0; n++) {
                for (int o = -n; o <= n && m > 0; o++) {
                    for (int p = -n; p <= n && m > 0; p++) {
                        if (Math.max(Math.abs(o), Math.abs(p)) == n) {
                            int q = i + o;
                            int r = j + p;
                            if (clientLevel.m_7232_(q, r)) {
                                MapCache.Chunk chunk = CHUNKS.get(ChunkPos.m_45589_(q, r));
                                if (chunk == null || l - chunk.time >= (n <= 4 ? 4000 : 30000)) {
                                    if (chunk == null) {
                                        chunk = new MapCache.Chunk();
                                        CHUNKS.put(ChunkPos.m_45589_(q, r), chunk);
                                    }

                                    scan(clientLevel, q, r, chunk);
                                    chunk.time = l;
                                    m--;
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private static void scan(ClientLevel clientLevel, int i, int j, MapCache.Chunk chunk) {
        MutableBlockPos mutableBlockPos = new MutableBlockPos();

        for (int k = 0; k < 16; k++) {
            for (int l = 0; l < 16; l++) {
                int m = (i << 4) + l;
                int n = (j << 4) + k;
                int o = clientLevel.m_6924_(Types.WORLD_SURFACE, m, n);
                mutableBlockPos.m_122178_(m, Math.max(clientLevel.m_141937_(), o - 1), n);
                BlockState blockState = clientLevel.m_8055_(mutableBlockPos);
                MapColor mapColor = blockState.m_284242_(clientLevel, mutableBlockPos);
                if (mapColor == MapColor.f_283808_) {
                    chunk.colors[k * 16 + l] = 0;
                } else {
                    int p = n - 1;
                    int q = clientLevel.m_7232_(m >> 4, p >> 4) ? clientLevel.m_6924_(Types.WORLD_SURFACE, m, p) : o;
                    Brightness brightness = o > q ? Brightness.HIGH : (o < q ? Brightness.LOW : Brightness.NORMAL);
                    chunk.colors[k * 16 + l] = mapColor.m_284280_(brightness);
                }
            }
        }
    }

    private static final class Chunk {
        final int[] colors = new int[256];
        long time;
    }
}
