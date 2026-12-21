package dev.shootermode.survival.npc;

final class SurvivorKitMagazineRules {
    private static final int SYNTHETIC_CAPACITY = 12;

    private SurvivorKitMagazineRules() {
    }

    static boolean distinct(Object object, Object object1) {
        return object != null && object1 != null && !object.equals(object1);
    }

    static int capacity(int i) {
        return i <= 0 ? 12 : Math.min(64, i);
    }

    static int total(int i, SurvivorMagazines.Slot slot, boolean bl) {
        byte b = switch (slot) {
            case PRIMARY -> 3;
            case BACKUP -> 1;
        };
        int j = Math.max(0, Math.min(64, i));
        return j * (b + (bl ? 1 : 0));
    }
}
