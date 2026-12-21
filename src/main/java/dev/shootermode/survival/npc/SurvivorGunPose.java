package dev.shootermode.survival.npc;

import net.minecraft.client.model.AnimationUtils;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.HumanoidArm;

final class SurvivorGunPose {
    private SurvivorGunPose() {
    }

    static void apply(ModelPart modelPart, ModelPart modelPart1, ModelPart modelPart2, HumanoidArm humanoidArm) {
        AnimationUtils.m_102097_(modelPart, modelPart1, modelPart2, humanoidArm == HumanoidArm.RIGHT);
        modelPart.f_104205_ = 0.0F;
        modelPart1.f_104205_ = 0.0F;
    }
}
