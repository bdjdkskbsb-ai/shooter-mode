package dev.shootermode.survival;

import dev.shootermode.net.Net;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Interaction;
import net.minecraftforge.network.PacketDistributor;

/** Ephemeral best-effort presentation hint. Nothing is saved, queued or
 * replayed; authoritative source/rows/marker have already been committed. */
final class RecoveryBodyPulse {
    private RecoveryBodyPulse() {}
    static void fresh(ServerLevel level, Interaction target) {
        try {
            var axis=RestingRecoveryBody.boundsAxis(target);
            if (axis==null || target.m_213877_() || target.m_9236_()!=level
                    || !RestingRecoveryBody.box(target,axis).equals(target.m_20191_())) return;
            String payload=target.m_19879_()+"|"+target.m_20148_()+"|"+
                level.m_46472_().m_135782_()+"|"+level.m_46467_()+"|"+axis.name();
            // Only current observers. A not-yet-tracked client safely sees
            // the existing static body. Do not retry or use StartTracking.
            Net.CH.send(PacketDistributor.TRACKING_ENTITY.with(()->target),
                new Net.S2C("recoverySettle",payload));
        } catch (RuntimeException | LinkageError unavailable) {
            // Optional visuals must never change or interrupt loot authority.
        }
    }
}
