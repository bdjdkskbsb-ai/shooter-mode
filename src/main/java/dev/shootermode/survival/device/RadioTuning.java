package dev.shootermode.survival.device;

import java.util.Objects;

public final class RadioTuning {
    public static final int MIN = 400;
    public static final int MAX = 499;
    private static final int FADE = 6;

    private RadioTuning() {
    }

    public static int wrap(int i) {
        return 400 + Math.floorMod(i - 400L, 100);
    }

    public static boolean locked(int i, RadioTuning.Signal signal) {
        return signal != null && Math.abs(clamp(i) - signal.centerTenths()) <= signal.toleranceTenths();
    }

    public static int strength(int i, RadioTuning.Signal signal) {
        if (signal == null) {
            return 0;
        } else {
            int j = Math.abs(clamp(i) - signal.centerTenths());
            int k = signal.toleranceTenths() + 6;
            return Math.max(0, (k - j) * 100 / k);
        }
    }

    public static int wrapChannel(int i) {
        return 1 + Math.floorMod(i - 1L, 4);
    }

    public static int rangedStrength(int i, int j, double d, int k) {
        if (i >= 0 && j >= 0 && k > 0 && Double.isFinite(d) && !(d < 0.0) && !(d > (double)k * k)) {
            int l = j + 6;
            if (i >= l) {
                return 0;
            } else {
                double e = 0.2 + 0.8 * (1.0 - Math.sqrt(d) / k);
                return Math.max(1, (int)Math.round((l - i) * 100.0 / l * e));
            }
        } else {
            return 0;
        }
    }

    private static int clamp(int i) {
        return Math.max(400, Math.min(499, i));
    }

    public record Signal(int centerTenths, int toleranceTenths, String transcript) {
        public Signal(int centerTenths, int toleranceTenths, String transcript) {
            if (centerTenths >= 400 && centerTenths <= 499 && toleranceTenths >= 0 && toleranceTenths <= 8) {
                Objects.requireNonNull(transcript, "transcript");
                this.centerTenths = centerTenths;
                this.toleranceTenths = toleranceTenths;
                this.transcript = transcript;
            } else {
                throw new IllegalArgumentException("Invalid simulated radio band");
            }
        }
    }
}
