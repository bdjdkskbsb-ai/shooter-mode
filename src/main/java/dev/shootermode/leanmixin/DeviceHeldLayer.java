package dev.shootermode.leanmixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.shootermode.client.FieldUiState;
import dev.shootermode.survival.device.FieldDeviceSlots;
import net.minecraft.client.model.ArmedModel;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Shadow;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value=ItemInHandLayer.class,remap=false)
abstract class DeviceHeldLayer {
    @Shadow @Final private ItemInHandRenderer f_234844_;
    @Shadow protected abstract void m_117184_(LivingEntity entity, ItemStack stack, ItemDisplayContext context,
        HumanoidArm arm, PoseStack pose, MultiBufferSource buffer, int light);

    @Redirect(method="m_6494_(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/LivingEntity;FFFFFF)V",
        at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;m_21205_()Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack shooterMode$deviceMainPresentation(LivingEntity entity){
        return FieldUiState.devicePresentation(entity)?ItemStack.f_41583_:entity.m_21205_();
    }

    /** Replace only the exact active offhand device's single third-person draw.
     * Other render layers may suppress the normal offhand due to the stored primary's
     * model; render our device with the ordinary hand transform, exactly once. */
    @Redirect(method="m_6494_(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/LivingEntity;FFFFFF)V",
        at=@At(value="INVOKE",target="Lnet/minecraft/client/renderer/entity/layers/ItemInHandLayer;m_117184_(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;Lnet/minecraft/world/entity/HumanoidArm;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V"))
    private void shooterMode$drawDevice(ItemInHandLayer<?,?> layer,LivingEntity entity,ItemStack stack,ItemDisplayContext context,
        HumanoidArm arm,PoseStack pose,MultiBufferSource buffer,int light) {
        if(!FieldUiState.devicePresentation(entity) || FieldDeviceSlots.kind(stack)==0 ||
            !ItemStack.m_41728_(stack,entity.m_21206_()) || arm!=entity.m_5737_().m_20828_()){
            m_117184_(entity,stack,context,arm,pose,buffer,light);
            return;
        }
        pose.m_85836_();
        try{
            ((ArmedModel)layer.m_117386_()).m_6002_(arm,pose);
            pose.m_252781_(Axis.f_252529_.m_252977_(-90f));
            pose.m_252781_(Axis.f_252436_.m_252977_(180f));
            boolean left=arm==HumanoidArm.LEFT;
            pose.m_252880_((left?-1f:1f)/16f,.125f,-.625f);
            f_234844_.m_269530_(entity,stack,context,left,pose,buffer,light);
        }finally{
            pose.m_85849_();
        }
    }
}
