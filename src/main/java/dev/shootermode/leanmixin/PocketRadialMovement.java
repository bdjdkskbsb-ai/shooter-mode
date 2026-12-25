package dev.shootermode.leanmixin;

import dev.shootermode.client.PocketRadial;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.player.KeyboardInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = KeyboardInput.class, remap = false)
abstract class PocketRadialMovement {
    @Redirect(method = "m_214106_(ZF)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/KeyMapping;m_90857_()Z"), remap = false)
    private boolean shooterMode$radialMovement(KeyMapping mapping) {
        return PocketRadial.movementDown(mapping);
    }
}
