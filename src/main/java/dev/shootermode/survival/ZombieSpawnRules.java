package dev.shootermode.survival;

final class ZombieSpawnRules {
    private ZombieSpawnRules() {
    }

    static boolean deny(boolean bl, boolean bl1, boolean bl2, boolean bl3) {
        return bl && bl1 && bl2 && !bl3;
    }

    static int armorPieces(int i) {
        return i < 46 ? 0 : (i < 94 ? 1 : 2);
    }

    static boolean weapon(int i) {
        return i < 4;
    }
}
