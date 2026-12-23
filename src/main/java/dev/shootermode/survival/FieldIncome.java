package dev.shootermode.survival;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;

public final class FieldIncome {
    static final int MAX = 99999;
    static final int PAY = 50;

    private FieldIncome() {
    }

    /** Shared read-only field eligibility; does not award or modify the account. */
    public static boolean allowed(ServerPlayer serverPlayer) {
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

    public static String offer(String string, ServerPlayer serverPlayer) {
        return allowed(serverPlayer) ? string + " и " + PAY + " наличными" : string;
    }

    public static String complete(String string, ServerPlayer serverPlayer) {
        if (!allowed(serverPlayer)) return string;
        CashAccount.grant(serverPlayer, PAY);
        return string + " Оплата +" + PAY + " наличными.";
    }
}
