package dev.shootermode.survival.npc;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider.Context;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent.RegisterRenderers;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber.Bus;

@EventBusSubscriber(modid = "shootermode", bus = Bus.MOD, value = Dist.CLIENT)
public final class SurvivorNpcClient {
    private SurvivorNpcClient() {
    }

    @SubscribeEvent
    public static void registerRenderers(RegisterRenderers registerRenderers) {
        registerRenderers.registerEntityRenderer(SurvivorNpcTypes.PEACEFUL.get(), SurvivorNpcClient.Renderer::new);
        registerRenderers.registerEntityRenderer(SurvivorNpcTypes.HOSTILE.get(), SurvivorNpcClient.Renderer::new);
        registerRenderers.registerEntityRenderer(SurvivorNpcTypes.MILITARY.get(), SurvivorNpcClient.Renderer::new);
        registerRenderers.registerEntityRenderer(SurvivorNpcTypes.MERCENARY.get(), SurvivorNpcClient.Renderer::new);
    }

    private static final class Renderer extends HumanoidMobRenderer<SurvivorNpc, HumanoidModel<SurvivorNpc>> {
        private static final ResourceLocation PEACEFUL = new ResourceLocation("shootermode", "textures/entity/peaceful_survivor.png");
        private static final ResourceLocation HOSTILE = new ResourceLocation("shootermode", "textures/entity/hostile_survivor.png");
        private static final ResourceLocation MILITARY = new ResourceLocation("shootermode", "textures/entity/military_survivor.png");
        private static final ResourceLocation MERCENARY = new ResourceLocation("shootermode", "textures/entity/mercenary_survivor.png");

        Renderer(Context context) {
            super(context, new SurvivorNpcClient.SurvivorModel(context.m_174023_(ModelLayers.f_171162_)), 0.45F);
            this.m_115326_(
                new HumanoidArmorLayer<>(
                    this,
                    new HumanoidModel(context.m_174023_(ModelLayers.f_171164_)),
                    new HumanoidModel(context.m_174023_(ModelLayers.f_171165_)),
                    context.m_266367_()
                )
            );
        }

        @Override
        public ResourceLocation m_5478_(SurvivorNpc survivorNpc) {
            return getTextureLocation(survivorNpc);
        }

        public ResourceLocation getTextureLocation(SurvivorNpc survivorNpc) {
            return switch (survivorNpc.faction()) {
                case SURVIVOR -> PEACEFUL;
                case MARAUDER -> HOSTILE;
                case MILITARY -> MILITARY;
                case MERCENARY -> MERCENARY;
            };
        }
    }

    private static final class SurvivorModel extends HumanoidModel<SurvivorNpc> {
        SurvivorModel(ModelPart modelPart) {
            super(modelPart);
        }

        @Override
        public void m_6973_(SurvivorNpc survivorNpc, float f, float g, float h, float i, float j) {
            setupAnim(survivorNpc, f, g, h, i, j);
        }

        public void setupAnim(SurvivorNpc survivorNpc, float f, float g, float h, float i, float j) {
            super.m_6973_(survivorNpc, f, g, h, i, j);
            ItemStack itemStack = survivorNpc.m_21205_();
            if (survivorNpc.m_6084_()
                && !survivorNpc.m_20159_()
                && !itemStack.m_41619_()
                && !itemStack.m_150930_(Items.f_42411_)
                && !itemStack.m_150930_(Items.f_42717_)) {
                if (survivorNpc.isGunReloading()) {
                    SurvivorGunPose.apply(this.f_102811_, this.f_102812_, this.f_102808_, survivorNpc.m_5737_());
                    this.f_102811_.f_104203_ += 0.65F;
                    this.f_102812_.f_104203_ += 0.65F;
                } else if (survivorNpc.isGunAiming()) {
                    SurvivorGunPose.apply(this.f_102811_, this.f_102812_, this.f_102808_, survivorNpc.m_5737_());
                }
            }
        }
    }
}
