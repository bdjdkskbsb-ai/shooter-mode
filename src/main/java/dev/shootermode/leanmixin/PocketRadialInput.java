package dev.shootermode.leanmixin;

import dev.shootermode.client.PocketRadial;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = KeyboardHandler.class, remap = false)
abstract class PocketRadialInput {
    @Inject(method = "m_90893_(JIIII)V", at = @At("HEAD"), cancellable = true, remap = false)
    private void shooterMode$defaultWheel(long window, int key, int scan, int action, int mods, CallbackInfo info) {
        PocketRadial.observeMovement(Minecraft.m_91087_(), window, key, scan, action, mods);
        if (PocketRadial.captureDefaultV(Minecraft.m_91087_(), window, key, scan, action, mods)) info.cancel();
    }
}
