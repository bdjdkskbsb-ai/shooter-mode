package dev.shootermode.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.shootermode.survival.RestingRecoveryBody;
import dev.shootermode.cosmetic.AppearancePreset;
import java.util.Map;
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

/** Static models with identical geometry. No live character renderer,
 * physics, or continual support sampling. A bounded optional
 * client transform settles into this exact same asset. */
final class RecoveryBodyVisual {
    private static final ResourceLocation MODEL = new ResourceLocation("shootermode","recovery_body");
    private static final Map<AppearancePreset,ResourceLocation> NPC_MODELS = Map.of(
        AppearancePreset.SURVEYOR, new ResourceLocation("shootermode","recovery_body_surveyor"),
        AppearancePreset.TRAIL_COURIER, new ResourceLocation("shootermode","recovery_body_trail_courier"),
        AppearancePreset.WORKSHOP_TRAVELER, new ResourceLocation("shootermode","recovery_body_workshop_traveler"));
    private static net.minecraft.client.model.geom.ModelPart helmet;
    private static final Map<String, ResourceLocation> HELMETS = Map.of(
        "iron", new ResourceLocation("minecraft", "textures/models/armor/iron_layer_1.png"),
        "gold", new ResourceLocation("minecraft", "textures/models/armor/gold_layer_1.png"),
        "diamond", new ResourceLocation("minecraft", "textures/models/armor/diamond_layer_1.png"));

    private RecoveryBodyVisual() {}
    static void registerModels(ModelEvent.RegisterAdditional event) { helmet = null; event.register(MODEL); NPC_MODELS.values().forEach(event::register); }

    static void render(Minecraft mc, Interaction target, RestingRecoveryBody.Axis axis,
                       PoseStack pose, Camera camera, Vec3 eye, float remaining) {
        var models = mc.m_91304_();
        var selected = RestingRecoveryBody.visualPreset(target).map(NPC_MODELS::get).orElse(MODEL);
        BakedModel model = models.getModel(selected);
        if (model == null || model == models.m_119409_()) model = models.getModel(MODEL);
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
            // Optional near-ground settling. Every original cuboid corner
            // stays within the unchanged collider throughout the sweep.
            if(remaining>0 && remaining<=1) {
                pose.m_85837_(0,.10*remaining,0);
                pose.m_252781_(new org.joml.Quaternionf().rotationX(
                    (float)Math.toRadians(-2.5*remaining)));
            }
            // The baked model is centered by ItemRenderer; seat its lowest
            // y vertex at the authoritative interaction floor.
            pose.m_85837_(0,.5,0);
            int light=LevelRenderer.m_109541_(mc.f_91073_,target.m_20183_());
            mc.m_91291_().m_115143_(FieldPacks.FIELD.get().m_7968_(),ItemDisplayContext.NONE,
                false,pose,mc.m_91269_().m_110104_(),light,OverlayTexture.f_118083_,model);
            ResourceLocation texture = HELMETS.get(RestingRecoveryBody.visualHelmet(target));
            if (texture != null) {
                if (helmet == null) helmet = mc.m_167973_()
                    .m_171103_(net.minecraft.client.model.geom.ModelLayers.f_171165_).m_171324_("head");
                // 8 px vanilla head fitted to the existing 6 px head, face up, neck at z=-7.6.
                pose.m_85837_(0, 3.4 / 16 - .5, -7.6 / 16);
                pose.m_252781_(new org.joml.Quaternionf().rotationX((float)Math.PI / 2));
                pose.m_85841_(.75F, .75F, .75F);
                var buffer = mc.m_91269_().m_110104_().m_6299_(
                    net.minecraft.client.renderer.RenderType.m_110431_(texture));
                helmet.m_104301_(pose, buffer, light, OverlayTexture.f_118083_);
            }
        } finally { pose.m_85849_(); }
    }
}
