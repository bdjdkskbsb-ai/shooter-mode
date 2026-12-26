package dev.shootermode.leanmixin;
import dev.shootermode.survival.SealedRecoveryBackpack;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value=Slot.class,remap=false)
abstract class RecoverySealSlots {
    @Inject(method="m_5857_(Lnet/minecraft/world/item/ItemStack;)Z",at=@At("HEAD"),cancellable=true,remap=false)
    private void shootermode$sealedPlacement(ItemStack stack,CallbackInfoReturnable<Boolean> ci) {
        if(SealedRecoveryBackpack.rejectNativePlacement((Slot)(Object)this,stack)) ci.setReturnValue(false);
    }
}
