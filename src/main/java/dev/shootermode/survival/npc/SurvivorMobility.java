package dev.shootermode.survival.npc;

import java.util.UUID;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;

final class SurvivorMobility {
    private static final AttributeModifier SURVIVAL_MOVE_BONUS = new AttributeModifier(
        UUID.fromString("6a7af7d1-84b2-45ef-b9d0-173c7760eac0"), "Shooter Mode survivor mobility", 0.22, Operation.MULTIPLY_TOTAL
    );

    private SurvivorMobility() {
    }

    static void apply(AttributeInstance attributeInstance, boolean bl) {
        if (attributeInstance != null) {
            if (bl && !attributeInstance.m_22109_(SURVIVAL_MOVE_BONUS)) {
                attributeInstance.m_22118_(SURVIVAL_MOVE_BONUS);
            }

            if (!bl && attributeInstance.m_22109_(SURVIVAL_MOVE_BONUS)) {
                attributeInstance.m_22130_(SURVIVAL_MOVE_BONUS);
            }
        }
    }
}
