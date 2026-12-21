package dev.shootermode.leanmixin;

import com.atsuishio.superbwarfare.data.gun.ShootParameters;
import dev.shootermode.survival.lean.LeanHook;
import dev.shootermode.survival.lean.LeanShot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Pseudo
@Mixin(targets = "com.atsuishio.superbwarfare.item.gun.GunItem", remap = false)
abstract class Sbw088Origins implements LeanHook {
    @ModifyArg(
        method = {
                "shoot(Lcom/atsuishio/superbwarfare/data/gun/GunData;Lnet/minecraft/world/entity/Entity;DZLjava/util/UUID;)V",
                "shoot(Lcom/atsuishio/superbwarfare/data/gun/GunData;Lnet/minecraft/world/entity/Entity;DZLjava/util/UUID;Lnet/minecraft/world/phys/Vec3;)V"
        },
        at = @At(
            value = "INVOKE",
            target = "Lcom/atsuishio/superbwarfare/item/gun/GunItem;shoot(Lcom/atsuishio/superbwarfare/data/gun/ShootParameters;)V",
            remap = false
        ),
        index = 0,
        require = 2,
        expect = 2,
        allow = 2,
        remap = false
    )
    private ShootParameters shooterMode$fromView(ShootParameters shootParameters) {
        return LeanShot.adapt(shootParameters);
    }
}
