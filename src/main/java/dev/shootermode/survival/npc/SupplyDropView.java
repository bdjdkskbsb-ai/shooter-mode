package dev.shootermode.survival.npc;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource.BufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Quaternionf;

/** A voxel mail plane, striped parachute and wooden parcel. Everything in this class is scenery. */
@Mod.EventBusSubscriber(modid = "shootermode", value = Dist.CLIENT)
public final class SupplyDropView {
    private static final Block CREAM = Blocks.f_50041_, TANGERINE = Blocks.f_50042_, SEA = Blocks.f_50103_;
    private static final Block INK = Blocks.f_50101_, GOLD = Blocks.f_50098_, GLASS = Blocks.f_50097_;
    private static final int[] SIDES = {-1, 1};
    private static SupplyDropSync.Flight flight;
    private static ClientLevel world;

    private SupplyDropView() {}

    static void receive(SupplyDropSync.Flight update) {
        ClientLevel level = Minecraft.m_91087_().f_91073_;
        if (update.start() < 0 || level == null || level.m_46472_() != Level.f_46428_) {
            clear();
            return;
        }
        world = level;
        flight = update;
    }

    @SubscribeEvent
    public static void unload(LevelEvent.Unload event) {
        if (event.getLevel() == world) clear();
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        clear();
    }

    private static void clear() {
        flight = null;
        world = null;
    }

    @SubscribeEvent
    public static void draw(RenderLevelStageEvent event) {
        if (flight == null || event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;
        Minecraft mc = Minecraft.m_91087_();
        if (mc.f_91073_ != world) {
            clear();
            return;
        }
        double age = world.m_46467_() - flight.start() + event.getPartialTick();
        if (age < 0) return;
        if (age >= SupplyDrop.TOUCHDOWN) {
            clear();
            return;
        }
        BlockPos site = flight.site();
        Vec3 eye = event.getCamera().m_90583_();
        if (!site.m_203195_(eye, 112)) return;
        PoseStack pose = event.getPoseStack();
        BufferSource buffers = mc.m_91269_().m_110104_();
        Model model = new Model(pose, buffers, mc.m_91289_());
        pose.m_85836_();
        try {
            pose.m_85837_(site.m_123341_() + .5 - eye.f_82479_, site.m_123342_() - eye.f_82480_, site.m_123343_() + .5 - eye.f_82481_);
            double since = age - SupplyDrop.RELEASE;
            if (since < SupplyDrop.RELEASE) {
                pose.m_85836_();
                pose.m_252781_(new Quaternionf().rotationY(.32F));
                pose.m_85837_(since * .57, SupplyDrop.HEIGHT + 2.4, 0);
                model.plane(age);
                pose.m_85849_();
            }
            if (since >= 0) {
                double progress = since / (SupplyDrop.TOUCHDOWN - SupplyDrop.RELEASE);
                double sway = Math.sin(progress * Math.PI) * Math.sin(progress * Math.PI * 5);
                double height = SupplyDrop.HEIGHT * (1 - progress) * (1 - .28 * progress);
                pose.m_85837_(sway * .85, height, 0);
                pose.m_252781_(new Quaternionf().rotationZ((float) sway * .09F));
                model.parcel(since, progress);
            }
        } finally {
            pose.m_85849_();
            buffers.m_109911_();
        }
    }

    private record Model(PoseStack pose, BufferSource buffers, BlockRenderDispatcher renderer) {
        void box(Block block, double x, double y, double z, double w, double h, double d) {
            pose.m_85836_();
            pose.m_85837_(x - w / 2, y - h / 2, z - d / 2);
            pose.m_85841_((float) w, (float) h, (float) d);
            renderer.m_110912_(block.m_49966_(), pose, buffers, LightTexture.f_173040_, OverlayTexture.f_118083_);
            pose.m_85849_();
        }

        void plane(double age) {
            box(CREAM, 0, 0, 0, 14, 2.8, 3);
            box(SEA, .5, -1.38, 0, 14.2, .55, 2.55);
            box(CREAM, 7.7, -.36, 0, 1.5, 2.08, 2.5);
            box(TANGERINE, 8.8, -.45, 0, .8, 1.5, 1.9);
            box(INK, 7.48, .92, 0, 1.2, .66, 2.54);
            box(GLASS, 8.10, .93, 0, .08, .39, 2.12);
            box(CREAM, -8.4, .35, 0, 3, 2.1, 2.2);
            box(SEA, -10, .7, 0, 1.6, 1.27, 1.55);
            box(SEA, -8.75, 2.15, 0, 2.7, 2.2, .55);
            box(SEA, -9.46, 3.6, 0, 1.5, 1.48, .55);
            box(TANGERINE, -9.46, 4.35, 0, 1.52, .52, .58);
            box(TANGERINE, -8.8, 2.38, 0, 2.77, .48, .59);
            box(CREAM, -8.82, 1.23, 0, 2.65, .47, 9);
            box(SEA, 1.1, .12, 0, 14, .4, 3.07);
            for (int side : SIDES) {
                box(TANGERINE, -8.87, 1.23, side * 4.67, 2.6, .51, .56);
                box(INK, 6.4, .9, side * 1.51, 1.26, .58, .12);
                for (int i = 0; i < 6; i++) box(INK, 4.6 - i * 1.39, .84, side * 1.52, .62, .56, .1);
                box(TANGERINE, -5.7, 0, side * 1.53, .72, 2.8, .12);
                box(SEA, 1.35, -.41, side * 4.8, 4.6, .64, 6.74);
                box(CREAM, .94, -.34, side * 9.35, 3.55, .5, 3.1);
                box(TANGERINE, .94, -.32, side * 11.44, 3.55, .6, 1.18);
                box(GOLD, .94, .03, side * 11.98, 3.6, .92, .26);
                box(TANGERINE, 2.04, -.8, side * 4.45, 4.2, 1.72, 1.74);
                box(INK, 4.17, -.8, side * 4.45, .38, 1.45, 1.5);
                pose.m_85836_();
                pose.m_85837_(4.56, -.8, side * 4.45);
                pose.m_252781_(new Quaternionf().rotationX((float) (age * .24 + side)));
                box(INK, 0, 0, 0, .13, .32, 4.16);
                box(INK, 0, 0, 0, .13, 4.16, .32);
                box(GOLD, .12, 0, 0, .5, .58, .58);
                pose.m_85849_();
            }
        }

        void parcel(double since, double progress) {
            float scale = (float) (1 + .54 * Math.sin(progress * Math.PI));
            pose.m_85841_(scale, scale, scale);
            box(Blocks.f_50618_, 0, .5, 0, 1, 1, 1);
            box(TANGERINE, 0, .5, 0, 1.035, .18, 1.035);
            box(GOLD, 0, .5, 0, .14, 1.02, 1.05);
            box(GOLD, 0, .5, 0, 1.05, 1.03, .14);
            if (since < 6) return;
            float open = (float) Math.min(1, (since - 6) / 37);
            float spread = .17F + .83F * open;
            float rise = .2F + 3.45F * open;
            for (int sx : SIDES) for (int sz : SIDES) {
                float x = sx * (1.94F * spread - .4F), z = sz * (1.49F * spread - .4F);
                float len = (float) Math.sqrt(x*x + z*z + rise*rise);
                pose.m_85836_();
                pose.m_85837_(sx * .4, .93, sz * .4);
                pose.m_252781_(new Quaternionf().rotationTo(0, 1, 0, x / len, rise / len, z / len));
                box(INK, 0, len / 2, 0, .052, len, .052);
                pose.m_85849_();
            }
            pose.m_85837_(0, .93 + rise, 0);
            pose.m_85841_(spread, spread, spread);
            for (int i = -4; i <= 4; i++) {
                int d = Math.abs(i);
                double z = d == 4 ? 1.65 : d == 3 ? 2.15 : 2.47;
                double y = 1.51 - d * d * .086;
                Block stripe = d == 0 ? GOLD : d % 2 == 0 ? TANGERINE : CREAM;
                box(stripe, .66 * i, y, 0, .666, .44, 2 * z - 1.4);
                for (int side : SIDES) {
                    box(stripe, .66 * i, y - .35, side * (z - .39), .664, .53, .8);
                    box(stripe, .66 * i, y - .82, side * z, .662, .52, .3);
                }
            }
        }
    }
}
