package dev.shootermode.survival.device.client;

final class PdaMapScale {
    private static final int[] HALF_SPAN = new int[]{64, 128, 256, 512, 1024};
    private static final double LIMIT = 3.0E7;
    private static int selected = 1;

    private PdaMapScale() {
    }

    static int selected() {
        return selected;
    }

    static void select(int i) {
        selected = next(0, i);
    }

    static int next(int i, int j) {
        return Math.max(0, Math.min(HALF_SPAN.length - 1, i + j));
    }

    static double blocksPerPixel(int i, int j) {
        return 2.0 * HALF_SPAN[i] / Math.max(1, j);
    }

    static double anchor(double d, double e, int i, int j, int k) {
        return clamp(d + e * (blocksPerPixel(j, i) - blocksPerPixel(k, i)));
    }

    static double clamp(double d) {
        return Math.max(-3.0E7, Math.min(3.0E7, d));
    }
}
