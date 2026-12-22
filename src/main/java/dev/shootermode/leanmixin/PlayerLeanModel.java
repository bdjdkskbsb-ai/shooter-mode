package dev.shootermode.leanmixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.shootermode.client.SurvivalControls;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = PlayerRenderer.class, remap = false)
abstract class PlayerLeanModel {
    @Inject(
        method = "m_7523_(Lnet/minecraft/client/player/AbstractClientPlayer;Lcom/mojang/blaze3d/vertex/PoseStack;FFF)V",
        at = @At("TAIL"),
        require = 1,
        remap = false
    )
    private void shooterMode$model(AbstractClientPlayer abstractClientPlayer, PoseStack poseStack, float f, float g, float h, CallbackInfo callbackInfo) {
        float i = SurvivalControls.amount(abstractClientPlayer);
        if (i != 0) {
            poseStack.m_252781_(Axis.f_252403_.m_252977_(i * -17.0F));
        }
    }
}
