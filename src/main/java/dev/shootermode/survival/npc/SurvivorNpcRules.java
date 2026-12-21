package dev.shootermode.survival.npc;

final class SurvivorNpcRules {
    static final int MAX_CANDIDATES = 14;
    static final int FALLBACK_MAX_CHARGES = 32;
    static final int APPROACH_TICKS = 160;

    private SurvivorNpcRules() {
    }

    static boolean verifiedSbwFallbackClassName(String string) {
        if (string == null) {
            return false;
        } else {
            String string1 = "com.atsuishio.superbwarfare.item.gun.";
            return string.startsWith(string1 + "handgun.")
                || string.startsWith(string1 + "rifle.")
                || string.startsWith(string1 + "smg.")
                || string.startsWith(string1 + "shotgun.")
                || string.startsWith(string1 + "sniper.");
        }
    }

    static boolean encounterRange(double d) {
        return d >= 324.0 && d <= 9216.0;
    }

    static boolean requestRange(double d) {
        return d >= 0.0 && d <= 144.0;
    }

    static boolean approachRange(double d) {
        return d >= 0.0 && d <= 256.0;
    }

    static boolean stationary(double d) {
        return d >= 0.0 && d <= 0.012;
    }

    static boolean reachableSeat(double d, boolean bl) {
        return bl && d >= 0.0 && d <= 12.25;
    }
}
