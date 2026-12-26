package dev.shootermode.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.shootermode.survival.RestingRecoveryBody;
import dev.shootermode.survival.pack.FieldPacks;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Interaction;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.ModelEvent;

/** One shared original static model. No live character renderer, skins,
 * per-body animation, physics, or continual support sampling. */
final class RecoveryBodyVisual {
    private static final ResourceLocation MODEL = new ResourceLocation("shootermode","recovery_body");
    private RecoveryBodyVisual() {}
    static void registerModels(ModelEvent.RegisterAdditional event) { event.register(MODEL); }

    static void render(Minecraft mc, Interaction target, RestingRecoveryBody.Axis axis,
                       PoseStack pose, Camera camera, Vec3 eye) {
        BakedModel model=mc.m_91304_().getModel(MODEL);
        if (model==null || model==mc.m_91304_().m_119409_()
                || !RestingRecoveryBody.box(target,axis).equals(target.m_20191_())) {
            RecoveryPackVisual.render(mc,target,pose,camera,eye);
            return;
        }
        pose.m_85836_();
        try {
            pose.m_85837_(target.m_20185_()-eye.f_82479_,target.m_20186_()-eye.f_82480_,
                target.m_20189_()-eye.f_82481_);
            if(axis==RestingRecoveryBody.Axis.X)pose.m_252781_(Axis.f_252436_.m_252977_(90F));
            // The baked model is centered by ItemRenderer; seat its lowest
            // y vertex at the authoritative interaction floor.
            pose.m_85837_(0,.5,0);
            int light=LevelRenderer.m_109541_(mc.f_91073_,target.m_20183_());
            mc.m_91291_().m_115143_(FieldPacks.FIELD.get().m_7968_(),ItemDisplayContext.NONE,
                false,pose,mc.m_91269_().m_110104_(),light,OverlayTexture.f_118083_,model);
        } finally { pose.m_85849_(); }
    }
}
