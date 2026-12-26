package dev.shootermode.leanmixin;
import dev.shootermode.survival.SealedRecoveryBackpack;
import net.minecraft.world.Container;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value=HopperBlockEntity.class,remap=false)
abstract class RecoverySealHopper {
    @Inject(method="m_59331_(Lnet/minecraft/world/Container;Lnet/minecraft/world/entity/item/ItemEntity;)Z",at=@At("HEAD"),cancellable=true,remap=false)
    private static void shootermode$noSealSuction(Container container,ItemEntity item,CallbackInfoReturnable<Boolean> ci) {
        if(SealedRecoveryBackpack.protectedDrop(item)) ci.setReturnValue(false);
    }
}
