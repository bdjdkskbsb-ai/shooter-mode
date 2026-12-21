package dev.shootermode.survival.npc;

final class SurvivorDefense {
    static final double MOB_DETECTION = 47.0;
    static final double NPC_SIGHT_RANGE = 47.0;
    static final double HOME_COMBAT_LEASH = 65.0;

    private SurvivorDefense() {
    }

    static boolean inMobRange(double d, double e) {
        return d >= 0.0 && d <= 2209.0 && e >= 0.0 && e <= 4225.0;
    }

    static boolean inPlayerPursuit(boolean bl, boolean bl1, double d, double e) {
        return (bl || bl1) && inMobRange(d, e);
    }

    static boolean recentAttack(int i) {
        return i >= 0 && i <= 100;
    }

    static boolean shouldEngage(boolean bl, double d, boolean bl1) {
        return !bl || bl1 || d >= 0.0 && d <= 16.0;
    }
}
