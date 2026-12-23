package dev.shootermode.client;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.platform.NativeImage;
import dev.shootermode.data.Settings;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

public class MapScreen extends Screen {
    private static final int N = 256;
    private static final double[] ZOOMS = new double[]{0.5, 1.0, 2.0, 4.0, 8.0};
    private static DynamicTexture texture;
    private static ResourceLocation location;
    private static int zoom = 2;
    private double cx;
    private double cz;
    private boolean followed = true;
    private long lastBuild;
    private double builtX = Double.NaN;
    private double builtZ = Double.NaN;
    private int builtZoom = -1;
    private int mx0;
    private int my0;
    private int size;

    public MapScreen() {
        super(Component.m_237113_("Карта"));
        LocalPlayer localPlayer = Minecraft.m_91087_().f_91074_;
        if (localPlayer != null) {
            this.cx = localPlayer.m_20185_();
            this.cz = localPlayer.m_20189_();
        }
    }

    @Override
    public boolean m_7043_() {
        return false;
    }

    private double bpp() {
        return ZOOMS[zoom];
    }

    private double scale() {
        return this.size / 256.0;
    }

    private double sx(double d) {
        return this.mx0 + this.size / 2.0 + (d - this.cx) / this.bpp() * this.scale();
    }

    private double sz(double d) {
        return this.my0 + this.size / 2.0 + (d - this.cz) / this.bpp() * this.scale();
    }

    private void rebuild() {
        Minecraft minecraft = Minecraft.m_91087_();
        if (texture == null) {
            texture = new DynamicTexture(256, 256, false);
            location = minecraft.m_91097_().m_118490_("shootermode_map", texture);
        }

        NativeImage nativeImage = texture.m_117991_();
        if (nativeImage != null) {
            double d = this.bpp();

            for (int i = 0; i < 256; i++) {
                int j = (int)Math.floor(this.cz + (i - 128.0 + 0.5) * d);

                for (int k = 0; k < 256; k++) {
                    int l = (int)Math.floor(this.cx + (k - 128.0 + 0.5) * d);
                    int m = MapCache.color(l, j);
                    nativeImage.m_84988_(k, i, m == 0 ? -14013910 : m);
                }
            }

            texture.m_117985_();
            this.lastBuild = System.currentTimeMillis();
            this.builtX = this.cx;
            this.builtZ = this.cz;
            this.builtZoom = zoom;
        }
    }

    @Override
    public void m_86600_() {
        LocalPlayer localPlayer = Minecraft.m_91087_().f_91074_;
        if (this.followed && localPlayer != null) {
            this.cx = localPlayer.m_20185_();
            this.cz = localPlayer.m_20189_();
        }
    }

    @Override
    public void m_88315_(GuiGraphics guiGraphics, int i, int j, float bb) {
        Minecraft minecraft = Minecraft.m_91087_();
        LocalPlayer localPlayer = minecraft.f_91074_;
        if (localPlayer != null) {
            MenuInk.dim(guiGraphics);
            this.size = Math.min(this.f_96543_ - 20, this.f_96544_ - 36);
            this.mx0 = (this.f_96543_ - this.size) / 2;
            this.my0 = 22;
            boolean bl = Math.abs(this.cx - this.builtX) > this.bpp() * 0.5 || Math.abs(this.cz - this.builtZ) > this.bpp() * 0.5 || this.builtZoom != zoom;
            if (bl || System.currentTimeMillis() - this.lastBuild > 500L) {
                this.rebuild();
            }

            MenuInk.panel(guiGraphics,this.mx0-2,this.my0-2,this.size+4,this.size+4,MenuInk.PANEL,MenuInk.LINE);
            guiGraphics.m_280588_(this.mx0, this.my0, this.mx0 + this.size, this.my0 + this.size);
            guiGraphics.m_280411_(location, this.mx0, this.my0, this.size, this.size, 0.0F, 0.0F, 256, 256, 256, 256);
            double d = 100.0;
            double e = 128.0 * this.bpp();

            for (double f = Math.floor((this.cx - e) / d) * d; f <= this.cx + e; f += d) {
                int k = (int)this.sx(f);
                guiGraphics.m_280509_(k, this.my0, k + 1, this.my0 + this.size, 587202559);
            }

            for (double q = Math.floor((this.cz - e) / d) * d; q <= this.cz + e; q += d) {
                int r = (int)this.sz(q);
                guiGraphics.m_280509_(this.mx0, r, this.mx0 + this.size, r + 1, 587202559);
            }

            String string1 = localPlayer.m_9236_().m_46472_().m_135782_().toString();
            JsonObject jsonObject = ClientState.mapInfo;
            if (jsonObject != null) {
                if (jsonObject.has("pt")) {
                    for (JsonElement jsonElement : jsonObject.getAsJsonArray("pt")) {
                        JsonObject jsonObject1 = jsonElement.getAsJsonObject();
                        if (jsonObject1.get("dim").getAsString().equals(string1)) {
                            int l = jsonObject1.has("o") ? jsonObject1.get("o").getAsInt() : -1;
                            int m = l < 0 ? HudOverlay.pointColor(jsonObject1, -1118482) : HudOverlay.teamColor(l);
                            double g = this.sx(jsonObject1.get("x").getAsDouble());
                            double h = this.sz(jsonObject1.get("z").getAsDouble());
                            double p = jsonObject1.get("r").getAsDouble() / this.bpp() * this.scale();
                            this.circle(guiGraphics, g, h, p, m);
                            this.marker(guiGraphics, g, h, m, jsonObject1.get("n").getAsString());
                        }
                    }
                }

                if (jsonObject.has("sp")) {
                    for (JsonElement jsonElement1 : jsonObject.getAsJsonArray("sp")) {
                        JsonObject jsonObject3 = jsonElement1.getAsJsonObject();
                        if (jsonObject3.get("dim").getAsString().equals(string1)) {
                            int u = HudOverlay.teamColor(jsonObject3.get("t").getAsInt());
                            this.diamond(
                                guiGraphics,
                                this.sx(jsonObject3.get("x").getAsDouble()),
                                this.sz(jsonObject3.get("z").getAsDouble()),
                                u,
                                jsonObject3.get("n").getAsString()
                            );
                        }
                    }
                }

                for (String string2 : new String[]{"br", "lobby"}) {
                    if (jsonObject.has(string2)) {
                        JsonObject jsonObject4 = jsonObject.getAsJsonObject(string2);
                        if (jsonObject4.get("dim").getAsString().equals(string1)) {
                            this.diamond(
                                guiGraphics,
                                this.sx(jsonObject4.get("x").getAsDouble()),
                                this.sz(jsonObject4.get("z").getAsDouble()),
                                string2.equals("br") ? -22016 : -3381505,
                                jsonObject4.get("n").getAsString()
                            );
                        }
                    }
                }
            }

            if (ClientState.inMatch() && ClientState.hud.has("zone")) {
                JsonObject jsonObject2 = ClientState.hud.getAsJsonObject("zone");
                this.circle(
                    guiGraphics,
                    this.sx(jsonObject2.get("x").getAsDouble()),
                    this.sz(jsonObject2.get("z").getAsDouble()),
                    jsonObject2.get("r").getAsDouble() / this.bpp() * this.scale(),
                    -43691
                );
            }

            if (Settings.bool("radarEnabled") || ClientState.isDowned()) {
                for (ClientState.Mate mate : ClientState.radar) {
                    Player player = localPlayer.m_9236_().m_46003_(mate.id());
                    double v = this.sx(player != null ? player.m_20185_() : mate.x());
                    double x = this.sz(player != null ? player.m_20189_() : mate.z());
                    if (mate.downed()) {
                        guiGraphics.m_280509_((int)v - 4, (int)x - 1, (int)v + 5, (int)x + 2, -52429);
                        guiGraphics.m_280509_((int)v - 1, (int)x - 4, (int)v + 2, (int)x + 5, -52429);
                    } else {
                        guiGraphics.m_280509_((int)v - 3, (int)x - 3, (int)v + 4, (int)x + 4, -16777216);
                        guiGraphics.m_280509_((int)v - 2, (int)x - 2, (int)v + 3, (int)x + 3, -11141291);
                    }

                    if (Settings.bool("radarNames")) {
                        guiGraphics.m_280056_(this.f_96547_, mate.name(), (int)v + 6, (int)x - 4, -1, true);
                    }
                }
            }

            double s = this.sx(localPlayer.m_20185_());
            double t = this.sz(localPlayer.m_20189_());
            double w = Math.toRadians(localPlayer.m_146908_());

            for (int n = 1; n <= 12; n++) {
                int z = (int)(s - Math.sin(w) * n);
                int o = (int)(t + Math.cos(w) * n);
                guiGraphics.m_280509_(z, o, z + 2, o + 2, -171);
            }

            guiGraphics.m_280509_((int)s - 3, (int)t - 3, (int)s + 4, (int)t + 4, -16777216);
            guiGraphics.m_280509_((int)s - 2, (int)t - 2, (int)s + 3, (int)t + 3, -1);
            guiGraphics.m_280618_();
            guiGraphics.m_280056_(this.f_96547_, "С", this.mx0 + this.size / 2 - 2, this.my0 + 2, -1, true);
            mapText(
                guiGraphics,
                this.f_96547_,
                "Карта — масштаб 1 пиксель = "
                    + (this.bpp() >= 1.0 ? (int)this.bpp() : this.bpp())
                    + " бл."
                    + (
                        ClientState.mapInfo != null && ClientState.mapInfo.get("full").getAsBoolean()
                            ? "   (режим админа: видны все точки)"
                            : "   (видны только союзники)"
                    ),
                this.f_96543_ / 2,
                6,
                -1
            );
            double y = this.cx + (i - (this.mx0 + this.size / 2.0)) / this.scale() * this.bpp();
            double ba = this.cz + (j - (this.my0 + this.size / 2.0)) / this.scale() * this.bpp();
            String string = i >= this.mx0 && i < this.mx0 + this.size && j >= this.my0 && j < this.my0 + this.size
                ? "X " + (int)Math.floor(y) + "  Z " + (int)Math.floor(ba) + "    "
                : "";
            mapText(
                guiGraphics,
                this.f_96547_,
                string + "ЛКМ-тянуть — двигать · колесо — масштаб · пробел — к себе · M/Esc — закрыть",
                this.f_96543_ / 2,
                this.my0 + this.size + 6,
                -5592406
            );
        }
    }

    /** Screen-local neutral chrome; preserve the existing map captions and fallback. */
    private static void mapText(GuiGraphics g,Font font,String string,int i,int j,int ignored) {
        int k=2*i;
        if(j==6) {
            MenuInk.panel(g,4,2,k-8,17,MenuInk.PANEL,MenuInk.LINE);
            MenuInk.label(g,font,string.replace("Карта — масштаб","КАРТА МАТЧА  /  масштаб")
                .replace("1 пиксель = ","1 px = "),12,j,k-24,MenuInk.PAPER);
        } else {
            MenuInk.panel(g,4,j-2,k-8,13,MenuInk.PANEL,MenuInk.LINE);
            if(font.m_92895_(string)>k-24) {
                int l=string.indexOf("ЛКМ-");
                String prefix=l<0?"":string.substring(0,l);
                string=prefix+"ЛКМ: двигать · Колесо: масштаб · Пробел: центр · Esc: выход";
            }
            MenuInk.label(g,font,string,12,j,k-24,MenuInk.QUIET);
        }
    }

    private void circle(GuiGraphics guiGraphics, double d, double e, double f, int i) {
        if (!(f < 2.0)) {
            int j = (int)Math.max(24.0, Math.min(160.0, f * 1.5));
            int k = i & 16777215 | -872415232;

            for (int l = 0; l < j; l++) {
                double g = (Math.PI * 2) * l / j;
                int m = (int)(d + Math.cos(g) * f);
                int n = (int)(e + Math.sin(g) * f);
                guiGraphics.m_280509_(m, n, m + 2, n + 2, k);
            }
        }
    }

    private void marker(GuiGraphics guiGraphics, double d, double e, int i, String string) {
        guiGraphics.m_280509_((int)d - 5, (int)e - 5, (int)d + 6, (int)e + 6, -16777216);
        guiGraphics.m_280509_((int)d - 4, (int)e - 4, (int)d + 5, (int)e + 5, i);
        guiGraphics.m_280137_(this.f_96547_, string, (int)d, (int)e - 16, -1);
    }

    private void diamond(GuiGraphics guiGraphics, double d, double e, int i, String string) {
        int j = (int)d;
        int k = (int)e;

        for (int l = -5; l <= 5; l++) {
            int m = 5 - Math.abs(l);
            guiGraphics.m_280509_(j - m - 1, k + l - 1, j + m + 2, k + l + 2, -16777216);
        }

        for (int n = -4; n <= 4; n++) {
            int o = 4 - Math.abs(n);
            guiGraphics.m_280509_(j - o, k + n, j + o + 1, k + n + 1, i);
        }

        guiGraphics.m_280056_(this.f_96547_, string, j + 8, k - 4, -1, true);
    }

    @Override
    public boolean m_7979_(double d, double e, int i, double f, double g) {
        if (i == 0) {
            this.followed = false;
            this.cx = this.cx - f / this.scale() * this.bpp();
            this.cz = this.cz - g / this.scale() * this.bpp();
            return true;
        } else {
            return super.m_7979_(d, e, i, f, g);
        }
    }

    @Override
    public boolean m_6050_(double e, double f, double d) {
        int i = Math.max(0, Math.min(ZOOMS.length - 1, zoom + (d < 0.0 ? 1 : -1)));
        zoom = i;
        return true;
    }

    @Override
    public boolean m_7933_(int i, int j, int k) {
        if (ClientBootstrap.OPEN_MAP.m_90832_(i, j)) {
            this.m_7379_();
            return true;
        } else if (i == 32) {
            this.followed = true;
            return true;
        } else {
            return super.m_7933_(i, j, k);
        }
    }
}
