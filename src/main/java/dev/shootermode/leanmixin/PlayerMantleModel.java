package dev.shootermode.leanmixin;

import dev.shootermode.client.MantleRender;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = PlayerModel.class, remap = false)
abstract class PlayerMantleModel {
    @Inject(method = "m_6973_(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V",
        at = @At("TAIL"), require = 1, remap = false)
    private void shooterMode$mantle(LivingEntity actor, float a, float b, float c, float d, float e, CallbackInfo ci) {
        if (actor instanceof Player player) MantleRender.animate((PlayerModel<?>)(Object)this, player);
    }
}
