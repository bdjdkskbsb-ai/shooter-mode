package dev.shootermode.leanmixin;

import dev.shootermode.client.LeanCameraHook;
import dev.shootermode.client.SurvivalControls;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = Camera.class, priority = 900, remap = false)
abstract class FieldCamera implements LeanCameraHook {
    @Shadow
    protected abstract void m_90584_(double d, double e, double f);

    @Inject(method = "m_90575_(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/world/entity/Entity;ZZF)V", at = @At("TAIL"), require = 1, remap = false)
    private void shooterMode$move(BlockGetter blockGetter, Entity entity, boolean bl, boolean bl1, float f, CallbackInfo callbackInfo) {
        Camera camera = (Camera)(Object)this;
        Vec3 vec3 = camera.m_90583_();
        Vec3 vec31 = SurvivalControls.camera(entity, vec3, bl, bl1);
        if (vec3 != vec31) {
            this.m_90584_(vec31.f_82479_, vec31.f_82480_, vec31.f_82481_);
        }
    }
}
