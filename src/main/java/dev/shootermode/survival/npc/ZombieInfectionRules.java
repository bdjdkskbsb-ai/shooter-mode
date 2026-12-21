package dev.shootermode.survival.npc;

final class ZombieInfectionRules {
    private ZombieInfectionRules() {
    }

    static boolean effective(boolean bl, float f, boolean bl1) {
        return !bl && Float.isFinite(f) && f > 0.0F && bl1;
    }

    static boolean infected(int i) {
        return i >= 0 && i < 25;
    }

    static int armorCount(int i, int j, int k) {
        return j > 0 && i >= 85 && i < 100 ? 1 : 0;
    }

    static boolean keepGun(int i, boolean bl) {
        return bl && i >= 98 && i < 100;
    }
}
