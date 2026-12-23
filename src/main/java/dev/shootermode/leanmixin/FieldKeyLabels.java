package dev.shootermode.leanmixin;

import dev.shootermode.client.PhysicalKeys;
import net.minecraft.client.KeyMapping;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = KeyMapping.class, remap = false)
abstract class FieldKeyLabels {
    @Inject(method = "m_90863_()Lnet/minecraft/network/chat/Component;", at = @At("HEAD"), cancellable = true, remap = false)
    private void shooterMode$label(CallbackInfoReturnable<Component> info) {
        KeyMapping binding = (KeyMapping)(Object)this;
        if (binding.m_90860_().startsWith("key.shootermode.")) {
            info.setReturnValue(Component.m_237113_(PhysicalKeys.label(binding)));
        }
    }
}
