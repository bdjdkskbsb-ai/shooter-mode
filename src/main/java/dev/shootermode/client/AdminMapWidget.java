package dev.shootermode.client;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.platform.NativeImage;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

final class AdminMapWidget extends AbstractWidget {
    private static final int N = 192;
    private static final double[] ZOOMS = new double[]{0.5, 1.0, 2.0, 4.0, 8.0, 16.0};
    private static DynamicTexture texture;
    private static ResourceLocation location;
    private final JsonObject map;
    private final String dimension;
    private final AdminMapWidget.ViewState view;
    private final IntSupplier tool;
    private final Consumer<JsonObject> action;
    private final IntConsumer selectPoint;
    private long lastBuild;
    private double builtX = Double.NaN;
    private double builtZ = Double.NaN;
    private int builtZoom = -1;
    private int mapX;
    private int mapY;
    private int mapSize;
    private boolean pressed;
    private boolean moved;
    private double pressX;
    private double pressY;
    private AdminMapWidget.Marker pressedMarker;
    private double dragX;
    private double dragZ;

    AdminMapWidget(
        int i,
        int j,
        int k,
        int l,
        JsonObject jsonObject,
        AdminMapWidget.ViewState viewState,
        IntSupplier intSupplier,
        Consumer<JsonObject> consumer,
        IntConsumer intConsumer
    ) {
        super(i, j, k, l, Component.m_237113_("Интерактивная карта"));
        this.map = jsonObject;
        this.dimension = jsonObject.has("dim") ? jsonObject.get("dim").getAsString() : "";
        this.view = viewState;
        this.tool = intSupplier;
        this.action = consumer;
        this.selectPoint = intConsumer;
    }

    private double bpp() {
        return ZOOMS[this.view.zoom];
    }

    private double scale() {
        return this.mapSize / 192.0;
    }

    private double sx(double d) {
        return this.mapX + this.mapSize / 2.0 + (d - this.view.cx) / this.bpp() * this.scale();
    }

    private double sz(double d) {
        return this.mapY + this.mapSize / 2.0 + (d - this.view.cz) / this.bpp() * this.scale();
    }

    private double worldX(double d) {
        return this.view.cx + (d - (this.mapX + this.mapSize / 2.0)) / this.scale() * this.bpp();
    }

    private double worldZ(double d) {
        return this.view.cz + (d - (this.mapY + this.mapSize / 2.0)) / this.scale() * this.bpp();
    }

    private boolean inside(double d, double e) {
        return this.mapSize > 0 && d >= this.mapX && d < this.mapX + this.mapSize && e >= this.mapY && e < this.mapY + this.mapSize;
    }

    private int color(JsonObject jsonObject, String string, int i) {
        if (!jsonObject.has(string)) {
            return i;
        } else {
            try {
                String string1 = jsonObject.get(string).getAsString();
                if (string1.startsWith("#")) {
                    string1 = string1.substring(1);
                }

                return 0xFF000000 | Integer.parseInt(string1, 16) & 16777215;
            } catch (RuntimeException runtimeException) {
                return i;
            }
        }
    }

    private int teamColor(int i) {
        return this.color(this.map, i == 0 ? "c0" : "c1", i == 0 ? -43691 : -11162881);
    }

    private List<AdminMapWidget.Marker> markers() {
        ArrayList arrayList = new ArrayList();
        if (this.map.has("spawns")) {
            for (JsonElement jsonElement : this.map.getAsJsonArray("spawns")) {
                JsonObject jsonObject = jsonElement.getAsJsonObject();
                if (jsonObject.get("dim").getAsString().equals(this.dimension)) {
                    int i = jsonObject.get("t").getAsInt();
                    arrayList.add(
                        new AdminMapWidget.Marker(
                            "spawn",
                            i,
                            jsonObject.get("i").getAsInt(),
                            this.map.get(i == 0 ? "n0" : "n1").getAsString(),
                            jsonObject.get("x").getAsDouble(),
                            jsonObject.get("z").getAsDouble(),
                            0.0,
                            this.teamColor(i)
                        )
                    );
                }
            }
        }

        int k = 0;

        for (JsonElement jsonElement1 : this.map.getAsJsonArray("points")) {
            JsonObject jsonObject1 = jsonElement1.getAsJsonObject();
            int j = k++;
            if (jsonObject1.get("dim").getAsString().equals(this.dimension)) {
                arrayList.add(
                    new AdminMapWidget.Marker(
                        "point",
                        -1,
                        j,
                        jsonObject1.get("n").getAsString(),
                        jsonObject1.get("x").getAsDouble(),
                        jsonObject1.get("z").getAsDouble(),
                        jsonObject1.get("r").getAsDouble(),
                        this.color(jsonObject1, "c", -8926)
                    )
                );
            }
        }

        return arrayList;
    }

    private void initializeView(List<AdminMapWidget.Marker> list) {
        if (!this.view.initialized) {
            if (!list.isEmpty()) {
                for (AdminMapWidget.Marker marker : list) {
                    this.view.cx = this.view.cx + marker.x();
                    this.view.cz = this.view.cz + marker.z();
                }

                this.view.cx = this.view.cx / list.size();
                this.view.cz = this.view.cz / list.size();
            } else {
                LocalPlayer localPlayer = Minecraft.m_91087_().f_91074_;
                if (localPlayer != null) {
                    this.view.cx = localPlayer.m_20185_();
                    this.view.cz = localPlayer.m_20189_();
                }
            }

            this.view.initialized = true;
        }
    }

    private void rebuild() {
        Minecraft minecraft = Minecraft.m_91087_();
        if (texture == null) {
            texture = new DynamicTexture(192, 192, false);
            location = minecraft.m_91097_().m_118490_("shootermode_admin_map", texture);
        }

        NativeImage nativeImage = texture.m_117991_();
        if (nativeImage != null) {
            double d = this.bpp();

            for (int i = 0; i < 192; i++) {
                int j = (int)Math.floor(this.view.cz + (i - 96.0 + 0.5) * d);

                for (int k = 0; k < 192; k++) {
                    int l = (int)Math.floor(this.view.cx + (k - 96.0 + 0.5) * d);
                    int m = MapCache.color(l, j);
                    nativeImage.m_84988_(k, i, m == 0 ? -14342875 : m);
                }
            }

            texture.m_117985_();
            this.lastBuild = System.currentTimeMillis();
            this.builtX = this.view.cx;
            this.builtZ = this.view.cz;
            this.builtZoom = this.view.zoom;
        }
    }

    @Override
    protected void m_87963_(GuiGraphics guiGraphics, int i, int j, float q) {
        Minecraft minecraft = Minecraft.m_91087_();
        LocalPlayer localPlayer = minecraft.f_91074_;
        if (localPlayer != null) {
            var list = this.markers();
            this.initializeView(list);
            this.mapSize = Math.min(this.f_93618_, this.f_93619_);
            this.mapX = this.m_252754_() + (this.f_93618_ - this.mapSize) / 2;
            this.mapY = this.m_252907_();
            boolean bl = Math.abs(this.view.cx - this.builtX) > this.bpp() * 0.5
                || Math.abs(this.view.cz - this.builtZ) > this.bpp() * 0.5
                || this.builtZoom != this.view.zoom;
            if (bl || System.currentTimeMillis() - this.lastBuild > 700L) {
                this.rebuild();
            }

            guiGraphics.m_280509_(this.mapX - 2, this.mapY - 2, this.mapX + this.mapSize + 2, this.mapY + this.mapSize + 2, -16777216);
            guiGraphics.m_280588_(this.mapX, this.mapY, this.mapX + this.mapSize, this.mapY + this.mapSize);
            if (location != null) {
                guiGraphics.m_280411_(location, this.mapX, this.mapY, this.mapSize, this.mapSize, 0.0F, 0.0F, 192, 192, 192, 192);
            }

            double d = 100.0;
            double e = 96.0 * this.bpp();

            for (double f = Math.floor((this.view.cx - e) / d) * d; f <= this.view.cx + e; f += d) {
                guiGraphics.m_280509_((int)this.sx(f), this.mapY, (int)this.sx(f) + 1, this.mapY + this.mapSize, 587202559);
            }

            for (double m = Math.floor((this.view.cz - e) / d) * d; m <= this.view.cz + e; m += d) {
                guiGraphics.m_280509_(this.mapX, (int)this.sz(m), this.mapX + this.mapSize, (int)this.sz(m) + 1, 587202559);
            }

            for (AdminMapWidget.Marker marker : list) {
                boolean bl1 = this.pressed && bl && same(this.pressedMarker, marker);
                double g = bl1 ? this.dragX : marker.x();
                double h = bl1 ? this.dragZ : marker.z();
                double k = this.sx(g);
                double l = this.sz(h);
                if (marker.kind().equals("point")) {
                    this.circle(guiGraphics, k, l, marker.radius() / this.bpp() * this.scale(), marker.color());
                    this.marker(guiGraphics, k, l, marker.color(), marker.name());
                } else {
                    this.diamond(guiGraphics, k, l, marker.color(), marker.name() + " " + (marker.index() + 1));
                }

                if (same(this.pressedMarker, marker)) {
                    guiGraphics.m_280637_((int)k - 8, (int)l - 8, 16, 16, -1);
                }
            }

            double n = this.sx(localPlayer.m_20185_());
            double o = this.sz(localPlayer.m_20189_());
            guiGraphics.m_280509_((int)n - 3, (int)o - 3, (int)n + 4, (int)o + 4, -16777216);
            guiGraphics.m_280509_((int)n - 2, (int)o - 2, (int)n + 3, (int)o + 3, -1);
            guiGraphics.m_280618_();
            guiGraphics.m_280509_(this.mapX, this.mapY, this.mapX + Math.min(this.mapSize, 190), this.mapY + 11, -2013265920);
            guiGraphics.m_280056_(
                Minecraft.m_91087_().f_91062_,
                "1 пиксель = " + (this.bpp() >= 1.0 ? (int)this.bpp() : this.bpp()) + " бл.",
                this.mapX + 3,
                this.mapY + 2,
                -1,
                false
            );
            if (this.inside(i, j)) {
                String string = "X " + (int)Math.floor(this.worldX(i)) + "  Z " + (int)Math.floor(this.worldZ(j));
                guiGraphics.m_280509_(
                    this.mapX,
                    this.mapY + this.mapSize - 11,
                    this.mapX + Minecraft.m_91087_().f_91062_.m_92895_(string) + 6,
                    this.mapY + this.mapSize,
                    -2013265920
                );
                int p = this.mapX + 3;
                guiGraphics.m_280056_(Minecraft.m_91087_().f_91062_, string, p, this.mapY + this.mapSize - 9, -1, false);
            }
        }
    }

    private static boolean same(AdminMapWidget.Marker marker, AdminMapWidget.Marker marker1) {
        return marker != null
            && marker1 != null
            && marker.kind().equals(marker1.kind())
            && marker.team() == marker1.team()
            && marker.index() == marker1.index();
    }

    private AdminMapWidget.Marker hit(double d, double e) {
        AdminMapWidget.Marker marker = null;
        double f = 10.0;

        for (AdminMapWidget.Marker marker1 : this.markers()) {
            double g = Math.hypot(d - this.sx(marker1.x()), e - this.sz(marker1.z()));
            if (g < f) {
                f = g;
                marker = marker1;
            }
        }

        return marker;
    }

    private void send(String string, AdminMapWidget.Marker marker, double d, double e) {
        JsonObject jsonObject = new JsonObject();
        jsonObject.addProperty("a", string);
        jsonObject.addProperty("x", d);
        jsonObject.addProperty("z", e);
        if (marker != null) {
            jsonObject.addProperty("i", marker.index());
            if (marker.team() >= 0) {
                jsonObject.addProperty("team", marker.team());
            }
        } else if (string.equals("spawnAddAt")) {
            jsonObject.addProperty("team", this.tool.getAsInt());
        }

        this.action.accept(jsonObject);
    }

    @Override
    public boolean m_6375_(double d, double e, int i) {
        if (!this.inside(d, e)) {
            return false;
        } else {
            AdminMapWidget.Marker marker = this.hit(d, e);
            if (i == 1) {
                if (marker != null) {
                    this.send(marker.kind().equals("point") ? "pointDelete" : "spawnDelete", marker, marker.x(), marker.z());
                }

                return true;
            } else if (i != 0) {
                return false;
            } else {
                this.pressed = true;
                this.moved = false;
                this.pressX = d;
                this.pressY = e;
                this.pressedMarker = marker;
                this.dragX = this.worldX(d);
                this.dragZ = this.worldZ(e);
                this.selectPoint.accept(marker != null && marker.kind().equals("point") ? marker.index() : -1);
                return true;
            }
        }
    }

    @Override
    public boolean m_7979_(double d, double e, int i, double f, double g) {
        if (this.pressed && i == 0) {
            if (Math.abs(d - this.pressX) + Math.abs(e - this.pressY) > 3.0) {
                this.moved = true;
            }

            if (!this.moved) {
                return true;
            } else {
                if (this.pressedMarker != null) {
                    this.dragX = this.worldX(d);
                    this.dragZ = this.worldZ(e);
                } else {
                    this.view.cx = this.view.cx - f / this.scale() * this.bpp();
                    this.view.cz = this.view.cz - g / this.scale() * this.bpp();
                }

                return true;
            }
        } else {
            return false;
        }
    }

    @Override
    public boolean m_6348_(double d, double e, int i) {
        if (this.pressed && i == 0) {
            AdminMapWidget.Marker marker = this.pressedMarker;
            boolean bl = this.moved;
            this.pressed = false;
            this.moved = false;
            this.pressedMarker = null;
            if (marker != null) {
                if (bl) {
                    this.send(marker.kind().equals("point") ? "pointMoveAt" : "spawnMoveAt", marker, this.dragX, this.dragZ);
                }
            } else if (!bl && this.inside(d, e)) {
                int j = this.tool.getAsInt();
                this.send(j == 2 ? "pointAddAt" : "spawnAddAt", null, this.worldX(d), this.worldZ(e));
            }

            return true;
        } else {
            return false;
        }
    }

    @Override
    public boolean m_6050_(double d, double e, double f) {
        if (!this.inside(d, e)) {
            return false;
        } else {
            this.view.zoom = Math.max(0, Math.min(ZOOMS.length - 1, this.view.zoom + (f < 0.0 ? 1 : -1)));
            return true;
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
        Font font = Minecraft.m_91087_().f_91062_;
        guiGraphics.m_280509_((int)d - 5, (int)e - 5, (int)d + 6, (int)e + 6, -16777216);
        guiGraphics.m_280509_((int)d - 4, (int)e - 4, (int)d + 5, (int)e + 5, i);
        guiGraphics.m_280137_(font, string, (int)d, (int)e - 16, -1);
    }

    private void diamond(GuiGraphics guiGraphics, double d, double e, int i, String string) {
        Font font = Minecraft.m_91087_().f_91062_;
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

        guiGraphics.m_280056_(font, string, j + 8, k - 4, -1, true);
    }

    @Override
    protected void m_168797_(NarrationElementOutput narrationElementOutput) {
        this.m_168802_(narrationElementOutput);
    }

    private record Marker(String kind, int team, int index, String name, double x, double z, double radius, int color) {
    }

    static final class ViewState {
        double cx;
        double cz;
        int zoom = 2;
        boolean initialized;

        void centerOnPlayer() {
            LocalPlayer localPlayer = Minecraft.m_91087_().f_91074_;
            if (localPlayer != null) {
                this.cx = localPlayer.m_20185_();
                this.cz = localPlayer.m_20189_();
                this.initialized = true;
            }
        }
    }
}
