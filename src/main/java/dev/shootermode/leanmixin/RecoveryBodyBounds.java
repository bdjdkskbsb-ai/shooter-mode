package dev.shootermode.leanmixin;

import dev.shootermode.survival.RestingRecoveryBody;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.world.entity.Interaction;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Scope the non-square bounding box to an individually marked vanilla
 * recovery interaction. Vanilla dimensions remain unchanged for all other entities. */
@Mixin(value=Interaction.class,remap=false)
abstract class RecoveryBodyBounds {
    @Unique private boolean shootermode$wasBody;
    @Inject(method="m_142242_()Lnet/minecraft/world/phys/AABB;",at=@At("RETURN"),cancellable=true,remap=false)
    private void shootermode$bodyBox(CallbackInfoReturnable<AABB> ci) {
        Interaction self=(Interaction)(Object)this;
        var axis=RestingRecoveryBody.boundsAxis(self);
        if(axis!=null)ci.setReturnValue(RestingRecoveryBody.box(self,axis));
    }
    @Inject(method="m_7350_(Lnet/minecraft/network/syncher/EntityDataAccessor;)V",at=@At("RETURN"),remap=false)
    private void shootermode$bodySync(EntityDataAccessor<?> key,CallbackInfo ci) {
        Interaction self=(Interaction)(Object)this;
        var axis=RestingRecoveryBody.boundsAxis(self);
        if(axis!=null || shootermode$wasBody) {
            shootermode$wasBody=axis!=null;
            self.m_6034_(self.m_20185_(),self.m_20186_(),self.m_20189_());
        }
    }
}
