package dev.shootermode.leanmixin;

import dev.shootermode.survival.FieldCraftPolicy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = AbstractContainerMenu.class, remap = false)
abstract class FieldCraftClicks {
    @Inject(method = "m_150399_(IILnet/minecraft/world/inventory/ClickType;Lnet/minecraft/world/entity/player/Player;)V", at = @At("HEAD"), cancellable = true, remap = false)
    private void shooterMode$noFieldCraft(int slot, int button, ClickType type, Player player, CallbackInfo info) {
        AbstractContainerMenu menu = (AbstractContainerMenu)(Object)this;
        if (FieldCraftPolicy.rejectClick(menu, slot, type, player)
                || dev.shootermode.survival.SealedRecoveryBackpack.rejectNativeClick(menu,slot,button,type,player)) {
            menu.m_182423_();
            info.cancel();
        }
    }
}
