package dev.shootermode.survival;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;

public final class FieldIncome {
    static final int MAX = 99999;
    static final int PAY = 50;

    private FieldIncome() {
    }

    static boolean allowed(ServerPlayer serverPlayer) {
        return serverPlayer != null
            && serverPlayer.m_6084_()
            && !serverPlayer.m_213877_()
            && serverPlayer.f_8941_.m_9290_() == GameType.SURVIVAL
            && SurvivalEvents.activeIn(serverPlayer.m_284548_())
            && !Reentry.guarded(serverPlayer);
    }

    static CompoundTag saved(ServerPlayer serverPlayer) {
        return serverPlayer.getPersistentData().m_128469_("PlayerPersisted");
    }

    public static int balance(ServerPlayer serverPlayer) {
        return SupplyAccount.balance(saved(serverPlayer));
    }

    static int room(ServerPlayer serverPlayer) {
        return Math.min(50, 99999 - balance(serverPlayer));
    }

    public static String offer(String string, ServerPlayer serverPlayer) {
        if (!allowed(serverPlayer)) {
            return string;
        } else {
            int i = room(serverPlayer);
            return string + (i > 0 ? " и " + i + " кредитов" : " · баланс полон");
        }
    }

    public static String complete(String string, ServerPlayer serverPlayer) {
        if (!allowed(serverPlayer)) {
            return string;
        } else {
            int i = room(serverPlayer);
            int j = balance(serverPlayer);
            if (i == 0) {
                return string + " Баланс полон.";
            } else {
                CompoundTag compoundTag = saved(serverPlayer).m_6426_();
                compoundTag.m_128405_("shootermode_survival_credit_v2", j + i);
                serverPlayer.getPersistentData().m_128365_("PlayerPersisted", compoundTag);
                return string + " Оплата +" + i + " · Баланс " + (j + i) + ".";
            }
        }
    }
}
