package dev.shootermode.survival;

import java.util.LinkedHashMap;

final class RegionRetry {
    private static final int MAX_PENDING = 256;
    private final LinkedHashMap<Long, Long> next = new LinkedHashMap<>();

    boolean ready(long l, long m) {
        return this.next.getOrDefault(l, Long.MIN_VALUE) <= m;
    }

    boolean begin(long l, long m, long n) {
        if (!this.ready(l, m)) {
            return false;
        } else {
            if (this.next.size() >= 256) {
                this.next.values().removeIf(long1 -> long1 <= m);
                if (this.next.size() >= 256) {
                    this.next.remove(this.next.keySet().iterator().next());
                }
            }

            this.next.put(l, m + n);
            return true;
        }
    }
}
