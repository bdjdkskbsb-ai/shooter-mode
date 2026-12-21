package dev.shootermode.survival.npc;

import java.util.LinkedHashMap;
import java.util.UUID;

final class SurvivorAggression {
    private static final int LIMIT = 32;
    private static final int REPEAT_WINDOW = 600;
    private static final int RETALIATION = 1800;
    private final LinkedHashMap<UUID, SurvivorAggression.Entry> entries = new LinkedHashMap<>();

    void hit(UUID uUID, long l) {
        SurvivorAggression.Entry entry = this.entries.remove(uUID);
        this.entries.entrySet().removeIf(entry1 -> l > entry1.getValue().repeatThrough && l >= entry1.getValue().attackUntil);
        if (this.entries.size() < 32) {
            boolean bl = entry != null && (l <= entry.repeatThrough || l < entry.attackUntil);
            this.entries.put(uUID, new SurvivorAggression.Entry(l + 600L, bl ? l + 1800L : l));
        }
    }

    boolean hostileTo(UUID uUID, long l) {
        SurvivorAggression.Entry entry = this.entries.get(uUID);
        return entry != null && l < entry.attackUntil;
    }

    void clear() {
        this.entries.clear();
    }

    private record Entry(long repeatThrough, long attackUntil) {
    }
}
