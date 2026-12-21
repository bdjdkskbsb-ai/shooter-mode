package dev.shootermode.client;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.shootermode.data.Settings;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.Font.DisplayMode;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.MultiBufferSource.BufferSource;
import net.minecraft.client.renderer.blockentity.BeaconRenderer;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.core.Direction.Axis;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent.Stage;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import org.joml.Matrix4f;

public final class MarkerRenderer {
    private static JsonObject parsedFrom;
    private static List<MarkerRenderer.Marker> markers = new ArrayList<>();
    private static final Map<String, MarkerRenderer.Zone> ZONES = new HashMap<>();

    private MarkerRenderer() {
    }

    private static int color(int i, boolean bl, int j, int k) {
        if (bl) {
            return 16768290;
        } else if (i == 0 || j == 0) {
            return HudOverlay.teamColor(0) & 16777215;
        } else {
            return i != 1 && j != 1 ? k & 16777215 : HudOverlay.teamColor(1) & 16777215;
        }
    }

    private static void parse(JsonObject jsonObject) {
        parsedFrom = jsonObject;
        markers = new ArrayList<>();
        if (jsonObject != null) {
            if (jsonObject.has("pt")) {
                for (JsonElement jsonElement : jsonObject.getAsJsonArray("pt")) {
                    JsonObject jsonObject1 = jsonElement.getAsJsonObject();
                    int i = jsonObject1.has("o") ? jsonObject1.get("o").getAsInt() : -1;
                    boolean bl = jsonObject1.has("c") && jsonObject1.get("c").getAsBoolean();
                    int j = jsonObject1.has("color") ? jsonObject1.get("color").getAsInt() : 16777215;
                    markers.add(
                        new MarkerRenderer.Marker(
                            jsonObject1.get("n").getAsString(),
                            jsonObject1.get("dim").getAsString(),
                            jsonObject1.get("x").getAsDouble(),
                            jsonObject1.get("y").getAsDouble(),
                            jsonObject1.get("z").getAsDouble(),
                            jsonObject1.has("r") ? jsonObject1.get("r").getAsDouble() : 0.0,
                            color(i, bl, -1, j),
                            true
                        )
                    );
                }
            }

            if (jsonObject.has("sp")) {
                for (JsonElement jsonElement1 : jsonObject.getAsJsonArray("sp")) {
                    JsonObject jsonObject2 = jsonElement1.getAsJsonObject();
                    markers.add(
                        new MarkerRenderer.Marker(
                            jsonObject2.get("n").getAsString(),
                            jsonObject2.get("dim").getAsString(),
                            jsonObject2.get("x").getAsDouble(),
                            jsonObject2.get("y").getAsDouble(),
                            jsonObject2.get("z").getAsDouble(),
                            0.0,
                            color(-1, false, jsonObject2.get("t").getAsInt(), 16777215),
                            false
                        )
                    );
                }
            }

            for (String string : new String[]{"br", "lobby"}) {
                if (jsonObject.has(string)) {
                    JsonObject jsonObject3 = jsonObject.getAsJsonObject(string);
                    markers.add(
                        new MarkerRenderer.Marker(
                            jsonObject3.get("n").getAsString(),
                            jsonObject3.get("dim").getAsString(),
                            jsonObject3.get("x").getAsDouble(),
                            jsonObject3.get("y").getAsDouble(),
                            jsonObject3.get("z").getAsDouble(),
                            0.0,
                            string.equals("br") ? 16755200 : 13395711,
                            false
                        )
                    );
                }
            }
        }
    }

    @SubscribeEvent
    public static void onRender(RenderLevelStageEvent renderLevelStageEvent) {
        if (renderLevelStageEvent.getStage() == Stage.AFTER_TRANSLUCENT_BLOCKS) {
            Minecraft minecraft = Minecraft.m_91087_();
            ClientLevel clientLevel = minecraft.f_91073_;
            if (clientLevel != null && minecraft.f_91074_ != null && Settings.bool("showMarkers")) {
                if (ClientState.mapInfo != parsedFrom) {
                    parse(ClientState.mapInfo);
                }

                if (!markers.isEmpty()) {
                    String string = clientLevel.m_46472_().m_135782_().toString();
                    PoseStack poseStack = renderLevelStageEvent.getPoseStack();
                    Vec3 vec3 = renderLevelStageEvent.getCamera().m_90583_();
                    BufferSource bufferSource = minecraft.m_91269_().m_110104_();
                    long l = System.currentTimeMillis();

                    for (MarkerRenderer.Marker marker : markers) {
                        if (marker.dim().equals(string)) {
                            double d = Math.hypot(marker.x() - vec3.f_82479_, marker.z() - vec3.f_82481_);
                            if (!(d > 600.0)) {
                                float[] f = new float[]{
                                    (marker.rgb() >> 16 & 0xFF) / 255.0F, (marker.rgb() >> 8 & 0xFF) / 255.0F, (marker.rgb() & 0xFF) / 255.0F
                                };
                                poseStack.m_85836_();
                                poseStack.m_85837_(marker.x() - vec3.f_82479_, marker.y() - vec3.f_82480_, marker.z() - vec3.f_82481_);
                                BeaconRenderer.m_112184_(
                                    poseStack,
                                    bufferSource,
                                    BeaconRenderer.f_112102_,
                                    renderLevelStageEvent.getPartialTick(),
                                    1.0F,
                                    clientLevel.m_46467_(),
                                    0,
                                    1024,
                                    f,
                                    0.2F,
                                    0.25F
                                );
                                poseStack.m_85849_();
                                bufferSource.m_109911_();
                                if (marker.zone() && marker.r() > 1.0) {
                                    drawZone(clientLevel, poseStack, bufferSource, vec3, marker, l);
                                }
                            }
                        }
                    }

                    for (MarkerRenderer.Marker marker1 : markers) {
                        if (marker1.dim().equals(string)) {
                            drawLabel(minecraft, poseStack, bufferSource, vec3, marker1);
                        }
                    }
                }
            }
        }
    }

    private static void drawZone(ClientLevel clientLevel, PoseStack poseStack, BufferSource bufferSource, Vec3 vec3, MarkerRenderer.Marker marker, long l) {
        String string = marker.dim() + marker.x() + "," + marker.z() + "," + marker.r();
        MarkerRenderer.Zone zone = ZONES.computeIfAbsent(string, string1 -> new MarkerRenderer.Zone());
        if (l - zone.built > 600L) {
            rebuild(clientLevel, zone, marker);
        }

        VertexConsumer vertexConsumer = bufferSource.m_6299_(RenderType.m_269166_());
        Matrix4f matrix4f = poseStack.m_85850_().m_252922_();
        int i = marker.rgb() >> 16 & 0xFF;
        int j = marker.rgb() >> 8 & 0xFF;
        int k = marker.rgb() & 0xFF;
        double d = l / 1000.0;

        for (int m = 0; m < zone.count; m++) {
            float f = zone.cells[m * 4];
            float g = zone.cells[m * 4 + 1];
            float h = zone.cells[m * 4 + 2];
            float n = zone.cells[m * 4 + 3];
            double e = 0.5 + 0.5 * Math.sin(d * 2.2 + f * 0.55 + h * 0.7);
            float o = (float)((n > 0.0F ? 0.34 : 0.13) + (n > 0.0F ? 0.1 : 0.07) * e);
            float p = (float)(f - vec3.f_82479_);
            float q = p + 1.0F;
            float r = (float)(g - vec3.f_82480_);
            float s = (float)(h - vec3.f_82481_);
            float t = s + 1.0F;
            int u = (int)(o * 255.0F);
            vertexConsumer.m_252986_(matrix4f, p, r, s).m_6122_(i, j, k, u).m_5752_();
            vertexConsumer.m_252986_(matrix4f, p, r, t).m_6122_(i, j, k, u).m_5752_();
            vertexConsumer.m_252986_(matrix4f, q, r, t).m_6122_(i, j, k, u).m_5752_();
            vertexConsumer.m_252986_(matrix4f, q, r, s).m_6122_(i, j, k, u).m_5752_();
        }

        bufferSource.m_109912_(RenderType.m_269166_());
    }

    private static void rebuild(ClientLevel clientLevel, MarkerRenderer.Zone zone, MarkerRenderer.Marker marker) {
        zone.built = System.currentTimeMillis();
        int i = (int)Math.ceil(marker.r());
        int j = (int)Math.floor(marker.x());
        int k = (int)Math.floor(marker.z());
        int l = (int)Math.floor(marker.y());
        int m = (2 * i + 1) * (2 * i + 1) * 4;
        if (zone.cells.length < m) {
            zone.cells = new float[m];
        }

        int n = 0;
        MutableBlockPos mutableBlockPos = new MutableBlockPos();

        for (int o = -i; o <= i; o++) {
            for (int p = -i; p <= i; p++) {
                double d = Math.hypot(o + 0.5 - (marker.x() - j), p + 0.5 - (marker.z() - k));
                if (!(d > marker.r())) {
                    int q = j + o;
                    int r = k + p;
                    if (clientLevel.m_7232_(q >> 4, r >> 4)) {
                        for (int s = l + 3; s >= l - 8; s--) {
                            BlockState blockState = clientLevel.m_8055_(mutableBlockPos.m_122178_(q, s - 1, r));
                            boolean bl = !blockState.m_60812_(clientLevel, mutableBlockPos).m_83281_() || !blockState.m_60819_().m_76178_();
                            if (bl) {
                                BlockState blockState1 = clientLevel.m_8055_(mutableBlockPos.m_122178_(q, s, r));
                                if (blockState1.m_60812_(clientLevel, mutableBlockPos).m_83281_() && blockState1.m_60819_().m_76178_()) {
                                    double e = blockState.m_60812_(clientLevel, mutableBlockPos.m_122178_(q, s - 1, r)).m_83281_()
                                        ? 0.89
                                        : blockState.m_60812_(clientLevel, mutableBlockPos).m_83297_(Axis.Y);
                                    zone.cells[n * 4] = q;
                                    zone.cells[n * 4 + 1] = (float)(s - 1 + Math.min(1.0, e) + 0.02);
                                    zone.cells[n * 4 + 2] = r;
                                    zone.cells[n * 4 + 3] = d > marker.r() - 1.3 ? 1.0F : 0.0F;
                                    n++;
                                    break;
                                }
                            }
                        }
                    }
                }
            }
        }

        zone.count = n;
    }

    private static void drawLabel(Minecraft minecraft, PoseStack poseStack, BufferSource bufferSource, Vec3 vec3, MarkerRenderer.Marker marker) {
        double d = marker.x() - vec3.f_82479_;
        double e = marker.y() + 7.0 - vec3.f_82480_;
        double f = marker.z() - vec3.f_82481_;
        double g = Math.sqrt(d * d + e * e + f * f);
        if (!(g > 600.0)) {
            Font font = minecraft.f_91062_;
            poseStack.m_85836_();
            poseStack.m_85837_(d, e, f);
            poseStack.m_252781_(minecraft.f_91063_.m_109153_().m_253121_());
            float h = 0.03F * Math.max(1.0F, (float)g / 9.0F);
            poseStack.m_85841_(-h, -h, h);
            Matrix4f matrix4f = poseStack.m_85850_().m_252922_();
            String string = " " + marker.name() + " ";
            int i = -872415232 | marker.rgb();
            font.m_271703_(string, -font.m_92895_(string) / 2.0F, 0.0F, -1, false, matrix4f, bufferSource, DisplayMode.SEE_THROUGH, i, 15728880);
            String string1 = (int)Math.hypot(marker.x() - vec3.f_82479_, marker.z() - vec3.f_82481_) + " м";
            font.m_271703_(string1, -font.m_92895_(string1) / 2.0F, 11.0F, -1, true, matrix4f, bufferSource, DisplayMode.SEE_THROUGH, 0, 15728880);
            poseStack.m_85849_();
            bufferSource.m_109911_();
        }
    }

    private record Marker(String name, String dim, double x, double y, double z, double r, int rgb, boolean zone) {
    }

    private static final class Zone {
        float[] cells = new float[0];
        int count;
        long built;
        double cx;
        double cz;
        double r;
    }
}
