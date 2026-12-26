package dev.shootermode.leanmixin;
import dev.shootermode.survival.FieldCraftPolicy;
import dev.shootermode.survival.SealedRecoveryBackpack;
import dev.shootermode.survival.pack.FieldGrid;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import dev.shootermode.survival.RecoverySealReturns;

@Mixin(value=Inventory.class,remap=false)
abstract class RecoverySealInventory {
    @Inject(method="m_36040_(ILnet/minecraft/world/item/ItemStack;)Z",at=@At("HEAD"),cancellable=true,remap=false)
    private void shootermode$sealedInsert(int slot,ItemStack stack,CallbackInfoReturnable<Boolean> ci) {
        Inventory inv=(Inventory)(Object)this;
        if(!SealedRecoveryBackpack.nativeSurvival(inv.f_35978_)) return;
        if(SealedRecoveryBackpack.is(stack)) ci.setReturnValue(FieldGrid.insertNativeSeal(inv,slot,stack));
        else if(!FieldGrid.safeNativeAdd(inv,slot,stack)) ci.setReturnValue(FieldGrid.redirectNativeAdd(inv,slot,stack));
    }
    @Inject(method="m_150076_(Lnet/minecraft/world/item/ItemStack;Z)V",at=@At("HEAD"),cancellable=true,remap=false)
    private void shootermode$returnIntact(ItemStack stack,boolean sync,CallbackInfo ci) {
        Inventory inv=(Inventory)(Object)this;
        if(RecoverySealReturns.relevant(inv,stack)) {
            RecoverySealReturns.placeBack(inv,stack,sync);
            ci.cancel();
        }
    }
}
