package dev.shootermode.survival;

public final class WaveReinforcementClock {
    public static final long INTERVAL = 300L;

    private WaveReinforcementClock() {
    }

    public static long next(long l) {
        return l > 9223372036854775507L ? Long.MAX_VALUE : l + 300L;
    }

    public static boolean due(long l, long m, long n) {
        return m > 0L && l >= m && l < n;
    }

    public static int budget(int i, int j) {
        if (i <= 0) {
            return 0;
        } else {
            int k = 8 + Math.min(7, i - 1) * 2;
            int l = i == 1 ? 64 : 88;
            return Math.max(0, Math.min(k, l - Math.max(0, j)));
        }
    }
}
