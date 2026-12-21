package dev.shootermode.survival.device;

import java.util.LinkedHashSet;
import java.util.UUID;

final class CacheSignalPolicy {
    static final int AREA_RADIUS = 45;
    private static final int AREA_MARGIN = 5;
    private static final int STORY_MARGIN = 14;
    static final long WAIT = 1500L;
    private static final int REMEMBERED = 96;
    private static final String[] FRAGMENTS = new String[]{
        "[Помехи] …связь… сх…р…н… приём…",
        "[Помехи] …не вскр… та…й…ник… слышишь?..",
        "[Помехи] …по…мехи… сп…о…т… повторя…",
        "[Помехи] …перед… т…ай…к…н… не разбо…",
        "[Помехи] …прин… с…хр…н… пропада…"
    };

    static CacheSignalPolicy.Presence presence(boolean bl, boolean bl1, boolean bl2, boolean bl3, boolean bl4, boolean bl5, boolean bl6) {
        if (!bl) {
            return CacheSignalPolicy.Presence.UNKNOWN;
        } else if (!bl1) {
            return CacheSignalPolicy.Presence.DEPLETED;
        } else if (!bl2) {
            return CacheSignalPolicy.Presence.UNKNOWN;
        } else if (bl3 && (!bl5 || bl6) && (!bl4 || bl5)) {
            return bl4 ? CacheSignalPolicy.Presence.STOCKED : CacheSignalPolicy.Presence.MIGRATE;
        } else {
            return CacheSignalPolicy.Presence.DEPLETED;
        }
    }

    static boolean nearArea(double d, double e, double f, int i, int j, int k) {
        double g = d - (i + 0.5);
        double h = f - (j + 0.5);
        byte b = 50;
        return Math.abs(e - (k + 0.5)) <= 14.0 && g * g + h * h <= b * b;
    }

    static String fragment(int i) {
        return FRAGMENTS[Math.floorMod(i, FRAGMENTS.length)];
    }

    private CacheSignalPolicy() {
    }

    static final class HintHistory {
        private long next = Long.MIN_VALUE;
        private int lastLine = -1;
        private final LinkedHashSet<UUID> delivered = new LinkedHashSet<>();

        boolean ready(long l) {
            return l >= this.next;
        }

        boolean seen(UUID uUID) {
            return this.delivered.contains(uUID);
        }

        String nextFragment(int i) {
            int j = Math.floorMod(i, CacheSignalPolicy.FRAGMENTS.length);
            if (j == this.lastLine) {
                j = (j + 1) % CacheSignalPolicy.FRAGMENTS.length;
            }

            this.lastLine = j;
            return CacheSignalPolicy.fragment(j);
        }

        boolean claim(UUID uUID, long l) {
            if (this.ready(l) && this.delivered.add(uUID)) {
                if (this.delivered.size() > 96) {
                    this.delivered.remove(this.delivered.iterator().next());
                }

                this.next = l + 1500L;
                return true;
            } else {
                return false;
            }
        }
    }

    static enum Presence {
        UNKNOWN,
        STOCKED,
        MIGRATE,
        DEPLETED;
    }
}
