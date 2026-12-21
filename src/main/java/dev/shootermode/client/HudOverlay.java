package dev.shootermode.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.shootermode.data.Settings;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.client.gui.overlay.ForgeGui;

public final class HudOverlay {
    private static final int RED = -43691;
    private static final int BLUE = -11162881;
    private static final int GRAY = -5592406;
    private static final int GOLD = -22016;

    private HudOverlay() {
    }

    static int teamColor(int i) {
        if (i != 0 && i != 1) {
            return -5592406;
        } else {
            JsonObject jsonObject = ClientState.mapInfo != null && ClientState.mapInfo.has("colors") ? ClientState.mapInfo : ClientState.hud;
            if (jsonObject != null && jsonObject.has("colors")) {
                JsonArray jsonArray = jsonObject.getAsJsonArray("colors");
                if (i < jsonArray.size()) {
                    return 0xFF000000 | jsonArray.get(i).getAsInt() & 16777215;
                }
            }

            return i == 0 ? -43691 : -11162881;
        }
    }

    static int pointColor(JsonObject jsonObject, int i) {
        return jsonObject.has("color") ? 0xFF000000 | jsonObject.get("color").getAsInt() & 16777215 : i;
    }

    public static void render(ForgeGui forgeGui, GuiGraphics guiGraphics, float f, int i, int j) {
        MatchUi.render(forgeGui, guiGraphics, f, i, j);
    }

    private static void big(GuiGraphics guiGraphics, Font font, String string, int i, int j, int k) {
        guiGraphics.m_280168_().m_85836_();
        guiGraphics.m_280168_().m_252880_(i, j, 0.0F);
        guiGraphics.m_280168_().m_85841_(2.5F, 2.5F, 1.0F);
        guiGraphics.m_280137_(font, string, 0, 0, k);
        guiGraphics.m_280168_().m_85849_();
    }

    private static String fmt(int i) {
        return String.format("%d:%02d", i / 60, i % 60);
    }

    static String arrow(LocalPlayer localPlayer, double d, double e) {
        double f = Math.toRadians(localPlayer.m_146908_());
        double g = -Math.sin(f);
        double h = Math.cos(f);
        double i = -Math.cos(f);
        double j = -Math.sin(f);
        double k = d * g + e * h;
        double l = d * i + e * j;
        double m = Math.toDegrees(Math.atan2(l, k));
        String[] strings = new String[]{"↑", "↗", "→", "↘", "↓", "↙", "←", "↖"};
        int n = (int)Math.round((m % 360.0 + 360.0) % 360.0 / 45.0) % 8;
        return strings[n];
    }

    static void drawRadar(GuiGraphics guiGraphics, Font font, LocalPlayer localPlayer, JsonObject jsonObject, int i) {
        Minecraft minecraft = Minecraft.m_91087_();
        byte b = 84;
        byte c = 6;
        int j = Settings.integer("radarRange");
        double d = b / 2.0;
        int k = c + b / 2;
        int l = i + b / 2;
        guiGraphics.m_280509_(c - 1, i - 1, c + b + 1, i + b + 1, -16777216);
        guiGraphics.m_280509_(c, i, c + b, i + b, -15066598);
        guiGraphics.m_280588_(c, i, c + b, i + b);
        if (Settings.bool("radarTerrain")) {
            ResourceLocation resourceLocation = RadarTerrain.get(minecraft, localPlayer.m_20185_(), localPlayer.m_20189_(), j);
            double e = (RadarTerrain.centerX - localPlayer.m_20185_()) / (2.0 * j) * b;
            double f = (RadarTerrain.centerZ - localPlayer.m_20189_()) / (2.0 * j) * b;
            guiGraphics.m_280168_().m_85836_();
            guiGraphics.m_280168_().m_85837_(e, f, 0.0);
            guiGraphics.m_280163_(resourceLocation, c, i, 0.0F, 0.0F, b, b, b, b);
            guiGraphics.m_280168_().m_85849_();
        }

        guiGraphics.m_280509_(k, i, k + 1, i + b, 872415231);
        guiGraphics.m_280509_(c, l, c + b, l + 1, 872415231);
        if (Settings.bool("radarMarkPoints") && jsonObject.has("caps")) {
            for (JsonElement jsonElement : jsonObject.getAsJsonArray("caps")) {
                JsonObject jsonObject1 = jsonElement.getAsJsonObject();
                double y = (jsonObject1.get("x").getAsDouble() - localPlayer.m_20185_()) / j * d;
                double g = (jsonObject1.get("z").getAsDouble() - localPlayer.m_20189_()) / j * d;
                double m = jsonObject1.get("r").getAsDouble() / j * d;
                int o = (int)Math.max(-d + 3.0, Math.min(d - 3.0, y));
                int p = (int)Math.max(-d + 3.0, Math.min(d - 3.0, g));
                int q = jsonObject1.get("o").getAsInt();
                int r = q < 0 ? pointColor(jsonObject1, -2236963) : teamColor(q);
                if (Math.abs(y) < d && Math.abs(g) < d && m > 2.0) {
                    guiGraphics.m_280637_((int)(k + y - m), (int)(l + g - m), (int)(m * 2.0), (int)(m * 2.0), r & 16777215 | -1728053248);
                }

                guiGraphics.m_280509_(k + o - 3, l + p - 3, k + o + 4, l + p + 4, r);
                guiGraphics.m_280056_(font, jsonObject1.get("n").getAsString(), k + o - 2, l + p - 3, -16777216, false);
            }
        }

        int x = ClientState.num("team");
        boolean bl1 = Settings.bool("radarNames");
        boolean bl2 = Settings.bool("radarDowned");

        for (ClientState.Mate mate : ClientState.radar) {
            if (!mate.downed() || bl2) {
                Player player = localPlayer.m_9236_().m_46003_(mate.id());
                double h = player != null ? player.m_20185_() : mate.x();
                double n = player != null ? player.m_20189_() : mate.z();
                double bd = (h - localPlayer.m_20185_()) / j * d;
                double be = (n - localPlayer.m_20189_()) / j * d;
                boolean bl = Math.abs(bd) > d - 3.0 || Math.abs(be) > d - 3.0;
                double s = Math.max(-d + 3.0, Math.min(d - 3.0, bd));
                double t = Math.max(-d + 3.0, Math.min(d - 3.0, be));
                int u = (int)(k + s);
                int v = (int)(l + t);
                if (mate.downed()) {
                    guiGraphics.m_280509_(u - 3, v - 1, u + 4, v + 2, -52429);
                    guiGraphics.m_280509_(u - 1, v - 3, u + 2, v + 4, -52429);
                } else {
                    int w = bl ? -13730510 : -11141291;
                    guiGraphics.m_280509_(u - 2, v - 2, u + 3, v + 3, -16777216);
                    guiGraphics.m_280509_(u - 1, v - 1, u + 2, v + 2, w);
                }

                if (bl1 && !bl) {
                    guiGraphics.m_280168_().m_85836_();
                    guiGraphics.m_280168_().m_252880_(u + 4, v - 3, 0.0F);
                    guiGraphics.m_280168_().m_85841_(0.6F, 0.6F, 1.0F);
                    guiGraphics.m_280056_(font, mate.name(), 0, 0, -1, true);
                    guiGraphics.m_280168_().m_85849_();
                }
            }
        }

        double z = Math.toRadians(localPlayer.m_146908_());
        int ba = (int)(-Math.sin(z) * 8.0);
        int bb = (int)(Math.cos(z) * 8.0);

        for (int bc = 1; bc <= 8; bc++) {
            guiGraphics.m_280509_(k + ba * bc / 8, l + bb * bc / 8, k + ba * bc / 8 + 1, l + bb * bc / 8 + 1, -171);
        }

        guiGraphics.m_280509_(k - 2, l - 2, k + 3, l + 3, -1);
        guiGraphics.m_280618_();
        guiGraphics.m_280056_(font, "С", k - 2, i + 1, -1, true);
    }
}
