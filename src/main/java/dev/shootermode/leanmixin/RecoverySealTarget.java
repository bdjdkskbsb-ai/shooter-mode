package dev.shootermode.leanmixin;
import dev.shootermode.survival.SealedRecoveryBackpack;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A protected loose seal remains explicitly targetable if ground deployment
 * is impossible; it is not a vanilla touch-pickable item. */
@Mixin(value=Entity.class,remap=false)
abstract class RecoverySealTarget {
    @Inject(method="m_6087_()Z",at=@At("HEAD"),cancellable=true,remap=false)
    private void shootermode$sealedTarget(CallbackInfoReturnable<Boolean> ci) {
        if ((Object)this instanceof ItemEntity item && (SealedRecoveryBackpack.is(item.m_32055_())
                || dev.shootermode.survival.pack.FieldPacks.portable(item.m_32055_())))
            ci.setReturnValue(true);
    }
}
