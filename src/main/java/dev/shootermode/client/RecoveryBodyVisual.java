package dev.shootermode.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.shootermode.survival.RestingRecoveryBody;
import dev.shootermode.cosmetic.AppearancePreset;
import java.util.Map;
import dev.shootermode.survival.pack.FieldPacks;
import net.minecraft.client.Camera;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.RenderType;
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
    private static ModelPart outer, inner;
    private record Textures(ResourceLocation outer, ResourceLocation inner) {
        Textures(String material) {
            this(new ResourceLocation("minecraft", "textures/models/armor/" + material + "_layer_1.png"),
                 new ResourceLocation("minecraft", "textures/models/armor/" + material + "_layer_2.png"));
        }
    }
    private static final Map<String, Textures> ARMOR = Map.of(
        "iron", new Textures("iron"), "gold", new Textures("gold"), "diamond", new Textures("diamond"));

    private RecoveryBodyVisual() {}
    static void registerModels(ModelEvent.RegisterAdditional event) { outer = inner = null; event.register(MODEL); NPC_MODELS.values().forEach(event::register); }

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
            renderArmor(mc, pose, light, RestingRecoveryBody.visualArmor(target));
            // Use the registered item model, never the generic sealed-loot model.
            var pack = switch (RestingRecoveryBody.visualPack(target)) {
                case "shootermode:field_pack" -> FieldPacks.FIELD;
                case "shootermode:expedition_pack" -> FieldPacks.EXPEDITION;
                default -> null;
            };
            if (pack != null) {
                pose.m_85837_(0, -.096, -.12);
                pose.m_252781_(new org.joml.Quaternionf().rotationX(-(float)Math.PI / 2));
                pose.m_85841_(.49F, .49F, .49F);
                mc.m_91291_().m_269128_(pack.get().m_7968_(), ItemDisplayContext.NONE,
                    light, OverlayTexture.f_118083_, pose, mc.m_91269_().m_110104_(), mc.f_91073_, 0);
            }
        } finally { pose.m_85849_(); }
    }

    private static void renderArmor(Minecraft mc, PoseStack pose, int light, RestingRecoveryBody.ArmorView view) {
        Textures helmet = ARMOR.get(view.helmet()), chest = ARMOR.get(view.chest());
        Textures legs = ARMOR.get(view.legs()), feet = ARMOR.get(view.feet());
        if (helmet == null && chest == null && legs == null && feet == null) return;
        if (outer == null) outer = mc.m_167973_().m_171103_(ModelLayers.f_171165_);
        if (inner == null) inner = mc.m_167973_().m_171103_(ModelLayers.f_171164_);
        if (helmet != null)
            part(mc, pose, light, outer, helmet.outer, "head", 0, 3.4, -7.6, .75F, .75F, .75F);
        if (legs != null) {
            torso(mc, pose, light, inner, legs.inner);
            legs(mc, pose, light, inner, legs.inner);
        }
        if (chest != null) {
            torso(mc, pose, light, outer, chest.outer);
            // Vanilla arm pivots are at +/-5, with the sleeve centre at +/-6.
            part(mc, pose, light, outer, chest.outer, "right_arm", -1.5, 2.05, -6, .60F, .90F, .82F);
            part(mc, pose, light, outer, chest.outer, "left_arm", 1.5, 2.05, -6, .60F, .90F, .82F);
        }
        if (feet != null) legs(mc, pose, light, outer, feet.outer);
    }

    private static void torso(Minecraft mc, PoseStack pose, int light, ModelPart root, ResourceLocation texture) {
        part(mc, pose, light, root, texture, "body", 0, 2.92, -6.55, .96F, .77F, 1.20F);
    }

    private static void legs(Minecraft mc, PoseStack pose, int light, ModelPart root, ResourceLocation texture) {
        // Vanilla legs start at model y=12. The recovery model hips sit at z=2.65.
        part(mc, pose, light, root, texture, "right_leg", -.23, 1.95, -8.39, .90F, .92F, .86F);
        part(mc, pose, light, root, texture, "left_leg", .23, 1.95, -8.39, .90F, .92F, .86F);
    }

    // Local model pixels relative to the existing settled body. Never mutate the baked parts.
    private static void part(Minecraft mc, PoseStack pose, int light, ModelPart root, ResourceLocation texture,
                             String name, double x, double y, double z, float sx, float sy, float sz) {
        pose.m_85836_();
        try {
            pose.m_85837_(x / 16, y / 16 - .5, z / 16);
            pose.m_252781_(new org.joml.Quaternionf().rotationX((float)Math.PI / 2));
            pose.m_85841_(sx, sy, sz);
            var buffer = mc.m_91269_().m_110104_().m_6299_(RenderType.m_110431_(texture));
            root.m_171324_(name).m_104301_(pose, buffer, light, OverlayTexture.f_118083_);
        } finally { pose.m_85849_(); }
    }
}
