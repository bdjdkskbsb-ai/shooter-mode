package dev.shootermode.leanmixin;

import dev.shootermode.client.PocketRadial;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = LocalPlayer.class, remap = false)
abstract class PocketRadialSprint {
    @Redirect(method = "m_8107_()V", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/KeyMapping;m_90857_()Z"), remap = false)
    private boolean shooterMode$radialMovement(KeyMapping mapping) {
        return PocketRadial.movementDown(mapping);
    }
}
