package dev.shootermode.leanmixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.shootermode.client.LeanAvatarPose;
import dev.shootermode.client.SurvivalControls;
import java.util.ArrayDeque;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = LivingEntityRenderer.class, remap = false)
abstract class PlayerLeanModel {
    @Unique
    private final ArrayDeque<LeanAvatarPose.Scope> shooterMode$leanScopes = new ArrayDeque<>();

    @Unique
    private boolean shooterMode$isPlayer(LivingEntity actor) {
        return actor instanceof AbstractClientPlayer && (Object)this instanceof PlayerRenderer;
    }

    @Inject(method = "m_7392_(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At("HEAD"), require = 1, remap = false)
    private void shooterMode$beginLean(LivingEntity actor, float yaw, float partial, PoseStack pose,
                                      MultiBufferSource buffers, int light, CallbackInfo ci) {
        if (!shooterMode$isPlayer(actor)) return;
        LeanAvatarPose.Scope parent = shooterMode$leanScopes.peek();
        boolean resume = parent != null && parent.active();
        if (resume) parent.restore();
        shooterMode$leanScopes.push(new LeanAvatarPose.Scope(resume));
    }

    @Inject(method = "m_7392_(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/model/EntityModel;m_6973_(Lnet/minecraft/world/entity/Entity;FFFFF)V", shift = At.Shift.AFTER),
            require = 1, remap = false)
    private void shooterMode$poseLean(LivingEntity actor, float yaw, float partial, PoseStack pose,
                                     MultiBufferSource buffers, int light, CallbackInfo ci) {
        if (!shooterMode$isPlayer(actor)) return;
        LeanAvatarPose.Scope scope = shooterMode$leanScopes.peek();
        if (scope != null && (Object)this instanceof PlayerRenderer renderer) {
            scope.pose(renderer.m_7200_(), SurvivalControls.amount((AbstractClientPlayer)actor));
        }
    }

    @Inject(method = "m_7392_(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;m_85849_()V", shift = At.Shift.BEFORE),
            require = 1, remap = false)
    private void shooterMode$restoreLean(LivingEntity actor, float yaw, float partial, PoseStack pose,
                                        MultiBufferSource buffers, int light, CallbackInfo ci) {
        if (!shooterMode$isPlayer(actor)) return;
        LeanAvatarPose.Scope scope = shooterMode$leanScopes.peek();
        if (scope != null) scope.restore();
    }

    @Inject(method = "m_7392_(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At("RETURN"), require = 1, remap = false)
    private void shooterMode$endLean(LivingEntity actor, float yaw, float partial, PoseStack pose,
                                    MultiBufferSource buffers, int light, CallbackInfo ci) {
        if (!shooterMode$isPlayer(actor) || shooterMode$leanScopes.isEmpty()) return;
        LeanAvatarPose.Scope scope = shooterMode$leanScopes.pop();
        scope.restore();
        LeanAvatarPose.Scope parent = shooterMode$leanScopes.peek();
        if (scope.resumeParent && parent != null) parent.resume();
    }
}
