package dev.shootermode.leanmixin;

import dev.shootermode.survival.FieldCraftPolicy;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.RecipeBookMenu;
import net.minecraft.world.item.crafting.Recipe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = RecipeBookMenu.class, remap = false)
abstract class FieldCraftRecipes {
    @Inject(method = "m_6951_(ZLnet/minecraft/world/item/crafting/Recipe;Lnet/minecraft/server/level/ServerPlayer;)V", at = @At("HEAD"), cancellable = true, remap = false)
    private void shooterMode$noRecipePlacement(boolean all, Recipe<?> recipe, ServerPlayer player, CallbackInfo info) {
        RecipeBookMenu<?> menu = (RecipeBookMenu<?>)(Object)this;
        if (FieldCraftPolicy.active(player) && FieldCraftPolicy.crafting(menu)) {
            menu.m_182423_();
            info.cancel();
        }
    }
}
