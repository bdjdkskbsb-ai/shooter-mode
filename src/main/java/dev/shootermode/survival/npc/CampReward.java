package dev.shootermode.survival.npc;

import dev.shootermode.survival.FieldIncome;
import dev.shootermode.survival.PeacefulRewardPlan;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;

/** A completed ordinary camp inspection is paid as one capacity-checked bundle. */
final class CampReward {
    private CampReward() {}

    private static String text(ServerPlayer player) {
        ErrandSupply.Reward reward = ErrandSupply.inspection();
        return reward.available() ? FieldIncome.offer(reward.text(), player) : reward.text();
    }

    static String invitation(ServerPlayer player) {
        return "Осмотри старый лагерь и вернись, если будешь рядом. Награда — " + text(player) + ".";
    }

    static String reminder(ServerPlayer player) {
        return "Расскажи, что увидел. Награда — " + text(player) + ".";
    }

    static String thanks(ServerPlayer player) {
        return "Спасибо за сведения о лагере. Твоя награда — " + text(player) + ".";
    }

    static boolean available() {
        return ErrandSupply.inspection().available();
    }

    private static PeacefulRewardPlan plan(ServerPlayer player) {
        ErrandSupply.Reward reward = ErrandSupply.inspection();
        return reward.available() ? PeacefulRewardPlan.prepare(player, null, 0, reward.items()) : null;
    }

    static boolean canPay(ServerPlayer player) {
        return plan(player) != null;
    }

    static boolean pay(CampRecovery campRecovery, int i, UUID owner, long time, ServerPlayer player) {
        if (player == null || !player.m_20148_().equals(owner)) return false;
        PeacefulRewardPlan plan = plan(player);
        return plan != null && plan.commit(() -> campRecovery.complete(i, owner, time));
    }
}
