package dev.shootermode.survival.npc;

import dev.shootermode.survival.SurvivalEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

final class OutpostLocation {
    private OutpostLocation() {
    }

    static boolean allowed(ServerLevel serverLevel, BlockPos blockPos, SurvivorNpc survivorNpc) {
        if (serverLevel.m_8802_(blockPos)) {
            return true;
        } else {
            return survivorNpc.m_9236_() == serverLevel && SurvivorCamp.resting(survivorNpc)
                ? !SurvivalEvents.waveThreatAt(serverLevel, blockPos) && SurvivorCamp.shelter(serverLevel, blockPos)
                : false;
        }
    }
}
