package dev.shootermode.survival.npc;

import java.util.UUID;

final class SurvivorGroups {
    static final double JOIN_RANGE = 30.0;
    static final double RETAIN_RANGE = 42.0;
    static final int CONTACT_MIN_TICKS = 40;
    static final int CONTACT_MAX_TICKS = 65;
    static final double START_FOLLOW_SQR = 64.0;
    static final double STOP_FOLLOW_SQR = 25.0;
    static final int MAX_FOLLOWERS = 3;
    static final int MISSING_GRACE_TICKS = 600;

    private SurvivorGroups() {
    }

    static boolean compatible(SurvivorNpcTypes.Faction faction, SurvivorNpcTypes.Faction faction1) {
        return faction1 == SurvivorNpcTypes.Faction.MERCENARY
            ? false
            : faction == SurvivorNpcTypes.Faction.MERCENARY || faction == SurvivorNpcTypes.Faction.MARAUDER == (faction1 == SurvivorNpcTypes.Faction.MARAUDER);
    }

    static boolean canFollow(SurvivorNpcTypes.Faction faction, UUID uUID, SurvivorNpcTypes.Faction faction1, UUID uUID1) {
        return !uUID.equals(uUID1) && compatible(faction, faction1) && (faction == SurvivorNpcTypes.Faction.MERCENARY || uUID.compareTo(uUID1) > 0);
    }

    static boolean confirmedContact(UUID uUID, UUID uUID1, long l, long m) {
        long n = m - l;
        return uUID != null && uUID.equals(uUID1) && n >= 40L && n <= 65L;
    }

    static boolean hostile(SurvivorNpcTypes.Faction faction, boolean bl) {
        return faction == SurvivorNpcTypes.Faction.MARAUDER || faction == SurvivorNpcTypes.Faction.MERCENARY && bl;
    }
}
