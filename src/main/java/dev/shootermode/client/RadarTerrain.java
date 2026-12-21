package dev.shootermode.client;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap.Types;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.MapColor.Brightness;

public final class RadarTerrain {
    private static final int N = 64;
    private static DynamicTexture texture;
    private static ResourceLocation location;
    public static double centerX;
    public static double centerZ;
    public static int range;
    private static long lastUpdate;

    private RadarTerrain() {
    }

    public static ResourceLocation get(Minecraft minecraft, double d, double e, int i) {
        long l = System.currentTimeMillis();
        if (texture == null) {
            texture = new DynamicTexture(64, 64, false);
            location = minecraft.m_91097_().m_118490_("shootermode_radar", texture);
        }

        if (l - lastUpdate > 400L || i != range) {
            lastUpdate = l;
            range = i;
            centerX = d;
            centerZ = e;
            update(minecraft, d, e, i);
        }

        return location;
    }

    private static void update(Minecraft minecraft, double d, double e, int i) {
        ClientLevel clientLevel = minecraft.f_91073_;
        NativeImage nativeImage = texture.m_117991_();
        if (clientLevel != null && nativeImage != null) {
            double f = 2.0 * i / 64.0;

            for (int j = 0; j < 64; j++) {
                for (int k = 0; k < 64; k++) {
                    int l = (int)Math.floor(d - i + (k + 0.5) * f);
                    int m = (int)Math.floor(e - i + (j + 0.5) * f);
                    if (!clientLevel.m_7232_(l >> 4, m >> 4)) {
                        nativeImage.m_84988_(k, j, 0);
                    } else {
                        int n = clientLevel.m_6924_(Types.WORLD_SURFACE, l, m);
                        BlockPos blockPos = new BlockPos(l, Math.max(clientLevel.m_141937_(), n - 1), m);
                        BlockState blockState = clientLevel.m_8055_(blockPos);
                        MapColor mapColor = blockState.m_284242_(clientLevel, blockPos);
                        if (mapColor == MapColor.f_283808_) {
                            nativeImage.m_84988_(k, j, 0);
                        } else {
                            int o = (int)Math.floor(m - f);
                            int p = clientLevel.m_7232_(l >> 4, o >> 4) ? clientLevel.m_6924_(Types.WORLD_SURFACE, l, o) : n;
                            Brightness brightness = n > p ? Brightness.HIGH : (n < p ? Brightness.LOW : Brightness.NORMAL);
                            nativeImage.m_84988_(k, j, mapColor.m_284280_(brightness));
                        }
                    }
                }
            }

            texture.m_117985_();
        }
    }
}
