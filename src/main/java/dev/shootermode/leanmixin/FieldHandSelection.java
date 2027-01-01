package dev.shootermode.leanmixin;

import dev.shootermode.survival.device.LogicalHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value=Inventory.class,remap=false)
abstract class FieldHandSelection implements LogicalHand.View {
    @Unique private LogicalHand shooterMode$hand;
    @Override public LogicalHand shooterMode$selection(){return shooterMode$hand;}
    @Override public void shooterMode$select(LogicalHand value){shooterMode$hand=value;}

    @Inject(method="m_36056_()Lnet/minecraft/world/item/ItemStack;",at=@At("HEAD"),cancellable=true,remap=false)
    private void shooterMode$main(CallbackInfoReturnable<ItemStack> result){
        if(shooterMode$hand==null)return;
        LogicalHand hand=LogicalHand.current((Inventory)(Object)this);
        if(hand!=null)result.setReturnValue(hand.active());
    }

    // Vanilla Q otherwise removes from the underlying hotbar index.
    @Inject(method="m_182403_(Z)Lnet/minecraft/world/item/ItemStack;",at=@At("HEAD"),cancellable=true,remap=false)
    private void shooterMode$noDrop(boolean whole,CallbackInfoReturnable<ItemStack> result){
        if(LogicalHand.current((Inventory)(Object)this)!=null)result.setReturnValue(ItemStack.f_41583_);
    }
}
