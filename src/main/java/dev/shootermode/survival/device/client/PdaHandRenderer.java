package dev.shootermode.survival.device.client;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.shootermode.ShooterMod;
import dev.shootermode.client.MapCache;
import dev.shootermode.client.FieldUiState;
import dev.shootermode.client.MantleRender;
import dev.shootermode.survival.device.FieldDeviceSlots;
import dev.shootermode.survival.pack.FieldLoadout;
import dev.shootermode.net.Net;
import dev.shootermode.survival.device.SurvivalDevices;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent.LoggingOut;
import net.minecraftforge.event.TickEvent.ClientTickEvent;
import net.minecraftforge.event.TickEvent.Phase;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber.Bus;
import org.joml.Matrix4f;

@EventBusSubscriber(modid = "shootermode", value = Dist.CLIENT, bus = Bus.FORGE)
public final class PdaHandRenderer {
    private static final int W = 160;
    private static final int H = 100;
    private static final int MAP_X = 14;
    private static final int MAP_Z = 16;
    private static final int MAP_W = 132;
    private static final int MAP_H = 66;
    private static final int STEP = 2;
    private static final int[][] SHELL = new int[][]{{0, 2, 7}, {2, 5, 3}, {5, 95, 0}, {95, 98, 3}, {98, 100, 7}};
    private static final ResourceLocation[] FACES = new ResourceLocation[]{
        new ResourceLocation("shootermode", "textures/item/survival_pda.png"),
        new ResourceLocation("shootermode", "textures/item/survival_civilian_tablet.png")
    };
    private static final int[][] FACE_PIXELS = new int[FACES.length][];
    private static final long TERRAIN_REFRESH = 850000000L;
    private static final int OPEN_DELAY = 5;
    private static DynamicTexture surface;
    private static ResourceLocation surfaceId;
    private static ClientLevel sampledLevel;
    private static ClientPacketListener markConnection;
    private static int centerX;
    private static int centerZ;
    private static int clientTicks;
    private static int sentAt = -200;
    private static int raiseAt = -200;
    private static int sampledZoom = -1;
    private static long refreshed;
    private static boolean dirty;
    private static boolean sampledTablet;
    private static Runnable queuedOpen;
    private static ClientLevel queuedLevel;
    private static ItemStack queuedStack = ItemStack.f_41583_;
    private static List<PdaHandRenderer.Mark> marks = List.of();

    private PdaHandRenderer() {
    }

    private static int[] deviceFace(boolean bl) {
        int i = bl ? 1 : 0;
        if (FACE_PIXELS[i] != null) {
            return FACE_PIXELS[i];
        } else {
            int[] j = new int[16000];

            try (
                InputStream inputStream = Minecraft.m_91087_().m_91098_().m_215595_(FACES[i]);
                NativeImage nativeImage = NativeImage.m_85058_(inputStream);
            ) {
                label78: {
                    if (nativeImage.m_84982_() >= 160 && nativeImage.m_85084_() >= 100) {
                        int k = 0;

                        while (true) {
                            if (k >= 100) {
                                break label78;
                            }

                            for (int l = 0; l < 160; l++) {
                                int m = l * nativeImage.m_84982_() / 256;
                                int n = k * nativeImage.m_85084_() / 128;
                                j[k * 160 + l] = nativeImage.m_84985_(m, n);
                            }

                            k++;
                        }
                    }

                    throw new IOException("undersized device face");
                }
            } catch (RuntimeException | IOException iOException) {
                ShooterMod.LOGGER.warn("Could not load held device face {}", FACES[i], iOException);
                Arrays.fill(j, abgr(bl ? 3424843 : 7569283));
            }

            FACE_PIXELS[i] = j;
            return j;
        }
    }

    public static void receiveJournal(JsonObject jsonObject) {
        Minecraft minecraft = Minecraft.m_91087_();
        JsonElement jsonElement = jsonObject.get("entries");
        if (jsonElement != null && jsonElement.isJsonArray() && minecraft.m_91403_() != null) {
            List list = PdaHandRenderer.JournalProjection.read(jsonObject);
            if (markConnection != minecraft.m_91403_() || !marks.equals(list)) {
                dirty = true;
            }

            markConnection = minecraft.m_91403_();
            marks = list;
        }
    }

    public static void raiseThenOpen(Runnable runnable) {
        Minecraft minecraft = Minecraft.m_91087_();
        if (!minecraft.f_91066_.m_92176_().m_90612_() || minecraft.f_91073_ == null || !holding(minecraft.f_91074_) || minecraft.f_91066_.f_92062_) {
            runnable.run();
        } else if (queuedOpen == null) {
            raiseAt = clientTicks;
            queuedLevel = minecraft.f_91073_;
            queuedStack = (isPda(minecraft.f_91074_.m_21205_()) ? minecraft.f_91074_.m_21205_() : minecraft.f_91074_.m_21206_()).m_41777_();
            queuedOpen = runnable;
        }
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent clientTickEvent) {
        if (clientTickEvent.phase == Phase.END) {
            clientTicks++;
            Minecraft minecraft = Minecraft.m_91087_();
            if (queuedOpen != null) {
                if (minecraft.f_91073_ == queuedLevel
                    && holding(minecraft.f_91074_)
                    && minecraft.f_91080_ == null
                    && minecraft.f_91074_.m_6084_()
                    && (ItemStack.m_41728_(queuedStack, minecraft.f_91074_.m_21205_()) || ItemStack.m_41728_(queuedStack, minecraft.f_91074_.m_21206_()))) {
                    if (clientTicks - raiseAt >= 5) {
                        Runnable runnable = queuedOpen;
                        queuedOpen = null;
                        queuedLevel = null;
                        queuedStack = ItemStack.f_41583_;
                        runnable.run();
                    }
                } else {
                    queuedOpen = null;
                    queuedLevel = null;
                    queuedStack = ItemStack.f_41583_;
                }
            }

            if (minecraft.f_91073_ != null
                && minecraft.f_91073_.m_46472_().equals(Level.f_46428_)
                && minecraft.f_91080_ == null
                && holding(minecraft.f_91074_)
                && !minecraft.f_91074_.m_5833_()
                && !minecraft.f_91074_.m_7500_()
                && minecraft.f_91066_.m_92176_().m_90612_()
                && !minecraft.f_91066_.f_92062_
                && minecraft.m_91403_() != null
                && clientTicks - sentAt >= 100) {
                sentAt = clientTicks;
                Net.toServer("journal", "{\"a\":\"open\"}");
            }
        }
    }

    @SubscribeEvent
    public static void logout(LoggingOut loggingOut) {
        Minecraft minecraft = Minecraft.m_91087_();
        if (surfaceId != null) {
            minecraft.m_91097_().m_118513_(surfaceId);
        }

        surface = null;
        surfaceId = null;
        sampledLevel = null;
        markConnection = null;
        marks = List.of();
        queuedOpen = null;
        queuedLevel = null;
        queuedStack = ItemStack.f_41583_;
        sentAt = clientTicks - 200;
        raiseAt = clientTicks - 200;
    }

    private static boolean isPda(ItemStack itemStack) {
        return SurvivalDevices.isAtlas(itemStack);
    }

    private static boolean holding(LocalPlayer localPlayer) {
        return localPlayer != null && (isPda(localPlayer.m_21205_()) || isPda(localPlayer.m_21206_()));
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void primaryDevicePresentation(RenderHandEvent event) {
        Minecraft mc=Minecraft.m_91087_();
        LocalPlayer player=mc.f_91074_;
        if(player!=null && mc.m_91288_()==player && FieldUiState.deviceHandsEnabled(mc)
            && FieldUiState.devicePresentation(player) && !MantleRender.ownsHands(player)
            && event.getHand()==InteractionHand.MAIN_HAND) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public static void render(RenderHandEvent renderHandEvent) {
        Minecraft minecraft = Minecraft.m_91087_();
        LocalPlayer localPlayer = minecraft.f_91074_;
        if (renderHandEvent.isCanceled()) {
            // The optional first-person equipment renderer cancels the opposite hand when
            // its primary model is held. The selected device is already in real offhand 40.
            // Recover only our two devices in this narrow visual case; never change inventory
            // or alter a non-device hand, vehicle, spectator, screen, or mantle animation.
            if (localPlayer == null || minecraft.m_91288_() != localPlayer || !minecraft.f_91066_.m_92176_().m_90612_()
                    || !FieldUiState.deviceHandsEnabled(minecraft) || localPlayer.m_20202_() != null
                    || MantleRender.ownsHands(localPlayer) || renderHandEvent.getHand() != InteractionHand.OFF_HAND
                    || !FieldLoadout.gun(localPlayer.m_21205_())
                    || !ItemStack.m_41728_(renderHandEvent.getItemStack(),localPlayer.m_21206_())) return;
            int kind = FieldDeviceSlots.kind(renderHandEvent.getItemStack());
            if (kind == 2) {
                // Radio uses its own original baked model. Resume rendering this exact
                // device ONLY, leaving all other canceled events untouched.
                renderHandEvent.setCanceled(false);
                return;
            }
            if (kind != 1) return;
            // PDA continues through its own existing rendering path below.
        }
        if (localPlayer != null && minecraft.f_91073_ != null && !localPlayer.m_5833_() && minecraft.f_91066_.m_92176_().m_90612_()) {
            boolean bl = renderHandEvent.getHand() == InteractionHand.MAIN_HAND;
            if (!isPda(renderHandEvent.getItemStack())) {
                if (bl && renderHandEvent.getItemStack().m_41619_() && localPlayer.m_21205_().m_41619_() && isPda(localPlayer.m_21206_())) {
                    renderHandEvent.setCanceled(true);
                }
            } else if (minecraft.m_91290_().m_114382_(localPlayer) instanceof PlayerRenderer playerRenderer) {
                renderHandEvent.setCanceled(true);
                boolean bl1 = localPlayer.m_21120_(bl ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND).m_41619_()
                    || !bl && FieldUiState.deviceHandsEnabled(minecraft) && FieldUiState.devicePresentation(localPlayer);
                HumanoidArm humanoidArm = bl ? localPlayer.m_5737_() : localPlayer.m_5737_().m_20828_();
                PoseStack poseStack = renderHandEvent.getPoseStack();
                MultiBufferSource multiBufferSource = renderHandEvent.getMultiBufferSource();
                int i = renderHandEvent.getPackedLight();
                float f = clientTicks - raiseAt + renderHandEvent.getPartialTick();
                float g = f < 0.0F || f > 12.0F ? 0.0F : (f < 5.0F ? smooth(f / 5.0F) : 1.0F - smooth((f - 5.0F) / 7.0F));
                float h = smooth((renderHandEvent.getInterpolatedPitch() + 5.0F) / 58.0F);
                float j = Mth.m_14031_(Mth.m_14116_(Math.max(0.0F, renderHandEvent.getSwingProgress())) * (float) Math.PI);
                poseStack.m_85836_();

                try {
                    if (bl1) {
                        poseStack.m_252880_(0.0F, -0.34F - 1.0F * renderHandEvent.getEquipProgress() + 0.1F * h + 0.16F * g, -0.77F - 0.2F * j);
                        poseStack.m_252781_(Axis.f_252529_.m_252977_(-43.0F + 35.0F * h + 23.0F * g + 15.0F * j));
                        if (!localPlayer.m_20145_()) {
                            poseStack.m_85836_();

                            try {
                                poseStack.m_252781_(Axis.f_252436_.m_252977_(90.0F));
                                arm(poseStack, multiBufferSource, i, localPlayer, playerRenderer, HumanoidArm.RIGHT);
                                arm(poseStack, multiBufferSource, i, localPlayer, playerRenderer, HumanoidArm.LEFT);
                            } finally {
                                poseStack.m_85849_();
                            }
                        }
                    } else {
                        int k = humanoidArm == HumanoidArm.RIGHT ? 1 : -1;
                        poseStack.m_252880_(k * 0.36F, -0.45F - 1.0F * renderHandEvent.getEquipProgress() + 0.1F * h + 0.09F * g, -0.76F - 0.14F * j);
                        poseStack.m_252781_(Axis.f_252529_.m_252977_(-31.0F + 26.0F * h + 18.0F * g + 10.0F * j));
                        poseStack.m_252781_(Axis.f_252403_.m_252977_(k * 10.0F));
                        poseStack.m_85841_(0.62F, 0.62F, 0.62F);
                        if (!localPlayer.m_20145_()) {
                            poseStack.m_85836_();

                            try {
                                poseStack.m_252880_(-k * 0.24F, 0.0F, 0.0F);
                                poseStack.m_252781_(Axis.f_252436_.m_252977_(90.0F));
                                arm(poseStack, multiBufferSource, i, localPlayer, playerRenderer, humanoidArm);
                            } finally {
                                poseStack.m_85849_();
                            }
                        }
                    }

                    poseStack.m_252781_(Axis.f_252436_.m_252977_(180.0F));
                    poseStack.m_252781_(Axis.f_252403_.m_252977_(180.0F));
                    poseStack.m_85841_(0.0055F, 0.0055F, 0.0055F);
                    poseStack.m_252880_(-80.0F, -50.0F, 0.0F);
                    drawDevice(
                        minecraft,
                        localPlayer,
                        poseStack,
                        multiBufferSource,
                        i,
                        renderHandEvent.getPartialTick(),
                        renderHandEvent.getItemStack().m_150930_(SurvivalDevices.CIVILIAN_TABLET.get())
                    );
                } finally {
                    poseStack.m_85849_();
                }
            }
        }
    }

    private static void arm(
        PoseStack poseStack, MultiBufferSource multiBufferSource, int i, LocalPlayer localPlayer, PlayerRenderer playerRenderer, HumanoidArm humanoidArm
    ) {
        int j = humanoidArm == HumanoidArm.RIGHT ? 1 : -1;
        poseStack.m_85836_();

        try {
            poseStack.m_252781_(Axis.f_252436_.m_252977_(92.0F));
            poseStack.m_252781_(Axis.f_252529_.m_252977_(45.0F));
            poseStack.m_252781_(Axis.f_252403_.m_252977_(-41 * j));
            poseStack.m_252880_(0.3F * j, -1.1F, 0.45F);
            if (humanoidArm == HumanoidArm.RIGHT) {
                playerRenderer.m_117770_(poseStack, multiBufferSource, i, localPlayer);
            } else {
                playerRenderer.m_117813_(poseStack, multiBufferSource, i, localPlayer);
            }
        } finally {
            poseStack.m_85849_();
        }
    }

    private static float smooth(float f) {
        f = Mth.m_14036_(f, 0.0F, 1.0F);
        return f * f * (3.0F - 2.0F * f);
    }

    private static void drawDevice(
        Minecraft minecraft, LocalPlayer localPlayer, PoseStack poseStack, MultiBufferSource multiBufferSource, int i, float f, boolean bl
    ) {
        if (surface == null) {
            surface = new DynamicTexture(160, 100, false);
            surface.m_117960_(false, false);
            surfaceId = minecraft.m_91097_().m_118490_("shootermode_held_pda", surface);
            dirty = true;
        }

        long l = System.nanoTime();
        int j = PdaMapScale.selected();
        double d = PdaMapScale.blocksPerPixel(j, 66);
        if (sampledLevel != minecraft.f_91073_
            || sampledZoom != j
            || sampledTablet != bl
            || dirty
            || l - refreshed >= 850000000L
            || Math.abs(localPlayer.m_146903_() - centerX) > 12
            || Math.abs(localPlayer.m_146907_() - centerZ) > 12) {
            int k = Math.floorDiv(localPlayer.m_146903_(), 8) * 8 + 4;
            int m = Math.floorDiv(localPlayer.m_146907_(), 8) * 8 + 4;
            buildSurface(minecraft.f_91073_, k, m, d, markConnection == minecraft.m_91403_() ? marks : List.of(), bl);
            sampledTablet = bl;
            sampledLevel = minecraft.f_91073_;
            sampledZoom = j;
            refreshed = l;
            dirty = false;
        }

        VertexConsumer vertexConsumer = multiBufferSource.m_6299_(RenderType.m_110497_(surfaceId));
        Matrix4f matrix4f = poseStack.m_85850_().m_252922_();
        float g = -0.8F;
        float h = bl ? 3.3F : 5.2F;

        for (int n = 0; n < SHELL.length; n++) {
            int[] o = SHELL[n];
            int p = o[0];
            int q = o[1];
            int r = o[2];
            int s = 160 - r;
            face(vertexConsumer, matrix4f, r, p, s, q, g, r / 160.0F, p / 100.0F, s / 160.0F, q / 100.0F, 16777215, 15728880);
            flat(vertexConsumer, matrix4f, r, p, s, q, h, bl ? 8950679 : 6320248, i);
            lineFace(vertexConsumer, matrix4f, s, p, s, q, g, h, 5398631, i);
            lineFace(vertexConsumer, matrix4f, r, q, r, p, g, h, 4016978, i);
            if (n == 0) {
                lineFace(vertexConsumer, matrix4f, r, p, s, p, g, h, 7635335, i);
            } else {
                int t = SHELL[n - 1][2];
                int u = Math.abs(t - r);
                if (u > 0) {
                    int v = Math.min(t, r);
                    lineFace(vertexConsumer, matrix4f, v, p, v + u, p, g, h, 7635335, i);
                    lineFace(vertexConsumer, matrix4f, 160 - v - u, p, 160 - v, p, g, h, 5398631, i);
                }
            }

            if (n == SHELL.length - 1) {
                lineFace(vertexConsumer, matrix4f, s, q, r, q, g, h, 3161156, i);
            }
        }

        float w = (float)(80.0 + (localPlayer.m_20185_() - centerX) / d);
        float x = (float)(49.0 + (localPlayer.m_20189_() - centerZ) / d);
        if (!(w < 18.0F) && !(x < 20.0F) && !(w > 142.0F) && !(x > 78.0F)) {
            poseStack.m_85836_();

            try {
                poseStack.m_252880_(w, x, 0.0F);
                poseStack.m_252781_(Axis.f_252403_.m_252977_(localPlayer.m_5675_(f) + 180.0F));
                Matrix4f matrix4f1 = poseStack.m_85850_().m_252922_();
                flat(vertexConsumer, matrix4f1, -2.7F, -2.0F, 2.7F, 4.0F, -1.05F, 2436641, 15728880);
                flat(vertexConsumer, matrix4f1, -1.0F, -4.0F, 1.0F, 4.0F, -1.15F, 16511416, 15728880);
                flat(vertexConsumer, matrix4f1, -2.0F, -2.0F, 2.0F, 1.6F, -1.15F, 16511416, 15728880);
            } finally {
                poseStack.m_85849_();
            }
        }
    }

    private static void face(
        VertexConsumer vertexConsumer, Matrix4f matrix4f, float f, float g, float h, float i, float j, float k, float l, float m, float n, int o, int p
    ) {
        vertex(vertexConsumer, matrix4f, f, i, j, k, n, o, p);
        vertex(vertexConsumer, matrix4f, h, i, j, m, n, o, p);
        vertex(vertexConsumer, matrix4f, h, g, j, m, l, o, p);
        vertex(vertexConsumer, matrix4f, f, g, j, k, l, o, p);
    }

    private static void flat(VertexConsumer vertexConsumer, Matrix4f matrix4f, float f, float g, float h, float i, float j, int k, int l) {
        face(vertexConsumer, matrix4f, f, g, h, i, j, 0.003125F, 0.005F, 0.003125F, 0.005F, k, l);
    }

    private static void lineFace(VertexConsumer vertexConsumer, Matrix4f matrix4f, float f, float g, float h, float i, float j, float k, int l, int m) {
        float n = 0.003125F;
        float o = 0.005F;
        vertex(vertexConsumer, matrix4f, f, g, j, n, o, l, m);
        vertex(vertexConsumer, matrix4f, h, i, j, n, o, l, m);
        vertex(vertexConsumer, matrix4f, h, i, k, n, o, l, m);
        vertex(vertexConsumer, matrix4f, f, g, k, n, o, l, m);
    }

    private static void vertex(VertexConsumer vertexConsumer, Matrix4f matrix4f, float f, float g, float h, float i, float j, int k, int l) {
        vertexConsumer.m_252986_(matrix4f, f, g, h).m_6122_(k >> 16 & 0xFF, k >> 8 & 0xFF, k & 0xFF, 255).m_7421_(i, j).m_85969_(l).m_5752_();
    }

    private static void buildSurface(ClientLevel clientLevel, int i, int j, double d, List<PdaHandRenderer.Mark> list, boolean bl) {
        NativeImage nativeImage = surface.m_117991_();
        if (nativeImage != null) {
            centerX = i;
            centerZ = j;
            int[] k = deviceFace(bl);

            for (int l = 0; l < 100; l++) {
                for (int m = 0; m < 160; m++) {
                    nativeImage.m_84988_(m, l, k[l * 160 + m]);
                }
            }

            nativeImage.m_84988_(0, 0, -1);

            for (byte c = 0; c < 66; c += 2) {
                int q = (int)Math.floor(j + (c + 1.0 - 33.0) * d);

                for (int b = 0; b < 132; b += 2) {
                    int n = (int)Math.floor(i + (b + 1.0 - 66.0) * d);
                    int o = MapCache.color(n, q);
                    int p = o != 0 ? o : abgr((b / 4 + c / 4) % 2 == 0 ? 2371110 : 2831916);
                    rect(nativeImage, 14 + b, 16 + c, 14 + b + 2, 16 + c + 2, p);
                }
            }

            if (clientLevel.m_46472_().equals(Level.f_46428_)) {
                for (PdaHandRenderer.Mark mark : list) {
                    if (mark.circle()) {
                        int r = 80 + (int)Math.round((mark.x() - i) / d);
                        int t = 49 + (int)Math.round((mark.z() - j) / d);
                        searchOutline(nativeImage, r, t, Math.max(2, (int)Math.ceil(mark.radius() / d)), mark.color());
                    }
                }

                for (PdaHandRenderer.Mark mark1 : list) {
                    if (!mark1.circle()) {
                        int s = 80 + (int)Math.round((mark1.x() + 0.5 - i) / d);
                        int u = 49 + (int)Math.round((mark1.z() + 0.5 - j) / d);
                        if (s >= 18 && u >= 20 && s < 142 && u < 78) {
                            if (mark1.exact()) {
                                rect(nativeImage, s - 2, u - 2, s + 3, u + 3, abgr(1515542));
                                rect(nativeImage, s - 1, u - 1, s + 2, u + 2, mark1.color());
                            } else {
                                rect(nativeImage, s - 3, u - 3, s + 4, u - 2, mark1.color());
                                rect(nativeImage, s - 3, u + 3, s + 4, u + 4, mark1.color());
                                rect(nativeImage, s - 3, u - 2, s - 2, u + 3, mark1.color());
                                rect(nativeImage, s + 3, u - 2, s + 4, u + 3, mark1.color());
                            }
                        }
                    }
                }
            }

            byte e = 80;
            rect(nativeImage, e - 3, 16, e + 4, 22, abgr(2437411));
            rect(nativeImage, e, 17, e + 1, 21, abgr(15003091));
            rect(nativeImage, e - 1, 18, e + 2, 19, abgr(15003091));
            surface.m_117985_();
        }
    }

    private static void searchOutline(NativeImage nativeImage, int i, int j, int k, int l) {
        if (i + k >= 14 && i - k < 146) {
            for (int m = Math.max(16, j - k); m <= Math.min(81, j + k); m++) {
                int n = m - j;
                int o = (int)Math.floor(Math.sqrt(k * k - n * n));
                int p = i - o;
                int q = i + o;
                if (p >= 14 && p < 146) {
                    nativeImage.m_84988_(p, m, l);
                }

                if (q != p && q >= 14 && q < 146) {
                    nativeImage.m_84988_(q, m, l);
                }
            }
        }
    }

    private static int abgr(int i) {
        return 0xFF000000 | i & 0xFF00 | (i & 0xFF) << 16 | i >> 16 & 0xFF;
    }

    private static void rect(NativeImage nativeImage, int i, int j, int k, int l, int m) {
        for (int n = j; n < l; n++) {
            for (int o = i; o < k; o++) {
                nativeImage.m_84988_(o, n, m);
            }
        }
    }

    @EventBusSubscriber(modid = "shootermode", value = Dist.CLIENT, bus = Bus.MOD)
    public static final class FaceReload {
        private FaceReload() {
        }

        @SubscribeEvent
        public static void register(RegisterClientReloadListenersEvent registerClientReloadListenersEvent) {
            registerClientReloadListenersEvent.registerReloadListener((ResourceManagerReloadListener)resourceManager -> {
                Arrays.fill(PdaHandRenderer.FACE_PIXELS, null);
                PdaHandRenderer.dirty = true;
            });
        }
    }

    static final class JournalProjection {
        static List<PdaHandRenderer.Mark> read(JsonObject jsonObject) {
            JsonElement jsonElement = jsonObject.get("entries");
            if (jsonElement != null && jsonElement.isJsonArray()) {
                ArrayList arrayList = new ArrayList();

                for (JsonElement jsonElement1 : jsonElement.getAsJsonArray()) {
                    if (arrayList.size() >= 288) {
                        break;
                    }

                    if (jsonElement1.isJsonObject()) {
                        try {
                            JsonObject jsonObject1 = jsonElement1.getAsJsonObject();
                            String string = jsonObject1.get("kind").getAsString();
                            if (PdaMapScreen.supportedKind(string)) {
                                int i = switch (string) {
                                    case "marker" -> 16306039;
                                    case "ally_marker" -> 8576453;
                                    case "npc" -> 10546093;
                                    case "vehicle" -> 9296366;
                                    case "radio" -> 14068731;
                                    case "activity" -> 16098424;
                                    default -> 0;
                                };
                                if (i != 0) {
                                    int j = jsonObject1.get("x").getAsBigDecimal().intValueExact();
                                    int l = jsonObject1.get("z").getAsBigDecimal().intValueExact();
                                    if (Math.abs((long)j) <= 30000000L && Math.abs((long)l) <= 30000000L) {
                                        int k = jsonObject1.has("radius") ? jsonObject1.get("radius").getAsBigDecimal().intValueExact() : 16;
                                        boolean bl = PdaMapScreen.point(string, jsonObject1.get("exact").getAsBoolean(), k);
                                        arrayList.add(
                                            new PdaHandRenderer.Mark(
                                                j,
                                                l,
                                                0xFF000000 | i & 0xFF00 | (i & 0xFF) << 16 | i >> 16 & 0xFF,
                                                bl,
                                                PdaMapScreen.areaRadius(k),
                                                PdaMapScreen.searchCircle(string, k)
                                            )
                                        );
                                    }
                                }
                            }
                        } catch (RuntimeException runtimeException) {
                        }
                    }
                }

                return List.copyOf(arrayList);
            } else {
                return List.of();
            }
        }
    }

    record Mark(int x, int z, int color, boolean exact, int radius, boolean circle) {
    }
}
