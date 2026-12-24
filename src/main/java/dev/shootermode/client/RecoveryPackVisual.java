package dev.shootermode.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.shootermode.survival.pack.FieldPacks;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Interaction;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.ModelEvent;

/** Client-only appearance of an existing public recovery interaction, never its hit box or contents. */
final class RecoveryPackVisual {
    static final ResourceLocation MODEL = new ResourceLocation("shootermode", "recovery_pack");
    private static final ResourceLocation SHADOW = new ResourceLocation("shootermode", "textures/entity/recovery_pack_shadow.png");
    private static final float HALF_W = .52F;
    private static final float HALF_D = .56F;

    private RecoveryPackVisual() {}

    static void registerModels(ModelEvent.RegisterAdditional event) {
        event.register(MODEL);
    }

    static void render(Minecraft minecraft, Interaction target, PoseStack pose, Camera camera, Vec3 eye) {
        BakedModel model = minecraft.m_91304_().getModel(MODEL);
        MultiBufferSource buffers = minecraft.m_91269_().m_110104_();
        pose.m_85836_();
        try {
            pose.m_85837_(target.m_20185_()-eye.f_82479_, target.m_20186_()-eye.f_82480_, target.m_20189_()-eye.f_82481_);
            if (model == null || model == minecraft.m_91304_().m_119409_()) {
                // Incomplete resource reload/pack: do not make a legitimate recovery target invisible.
                pose.m_85837_(0, .42, 0);
                pose.m_252781_(camera.m_253121_());
                pose.m_85841_(1.2F, 1.2F, 1.2F);
                minecraft.m_91291_().m_269128_(FieldPacks.FIELD.get().m_7968_(), ItemDisplayContext.FIXED,
                    12583104, OverlayTexture.f_118083_, pose, buffers, minecraft.f_91073_, 0);
                return;
            }

            // Stable in world space; the baked bag has its outward pocket facing up, not the camera.
            final float yaw = target.m_146908_();
            pose.m_252781_(Axis.f_252436_.m_252977_(yaw));
            drawContactShadow(minecraft, target, yaw, pose, buffers);

            // ItemRenderer centers 0..1 model coordinates around the origin; seat the underside at the target.
            pose.m_85837_(0, .52, 0);
            final int light = LevelRenderer.m_109541_(minecraft.f_91073_, target.m_20183_());
            minecraft.m_91291_().m_115143_(FieldPacks.FIELD.get().m_7968_(), ItemDisplayContext.NONE,
                false, pose, buffers, light, OverlayTexture.f_118083_, model);
        } finally {
            pose.m_85849_();
        }
    }

    // Only an ordinary near-flat solid support gets a short contact shadow. Never project it
    // through ledges or down from a target in the air; the interaction position stays authoritative.
    private static void drawContactShadow(Minecraft minecraft, Interaction target, float yaw,
                                          PoseStack pose, MultiBufferSource buffers) {
        double base = Math.rint(target.m_20186_());
        if (Math.abs(base - target.m_20186_()) > .06) return;
        double angle = Math.toRadians(yaw), c = Math.cos(angle), s = Math.sin(angle);
        for (int ix=-1;ix<=1;ix++) {
            for (int iz=-1;iz<=1;iz++) {
                float x=ix*HALF_W, z=iz*HALF_D;
                BlockPos support = BlockPos.m_274561_(target.m_20185_()+x*c+z*s, base-.01,
                    target.m_20189_()-x*s+z*c);
                if (!minecraft.f_91073_.m_8055_(support).m_60804_(minecraft.f_91073_, support)) return;
            }
        }
        RenderType type = RenderType.m_110485_(SHADOW);
        VertexConsumer v = buffers.m_6299_(type);
        PoseStack.Pose matrix = pose.m_85850_();
        float y = (float)(base-target.m_20186_()+.009);
        shadowVertex(v, matrix, -HALF_W, y, -HALF_D, 0, 0);
        shadowVertex(v, matrix, -HALF_W, y, HALF_D, 0, 1);
        shadowVertex(v, matrix, HALF_W, y, HALF_D, 1, 1);
        shadowVertex(v, matrix, HALF_W, y, -HALF_D, 1, 0);
    }

    private static void shadowVertex(VertexConsumer v, PoseStack.Pose matrix,
                                     float x, float y, float z, float u, float w) {
        v.m_252986_(matrix.m_252922_(), x, y, z).m_6122_(255, 255, 255, 255)
            .m_7421_(u, w).m_7122_(0, 10).m_85969_(240)
            .m_252939_(matrix.m_252943_(), 0, 1, 0).m_5752_();
    }
}
