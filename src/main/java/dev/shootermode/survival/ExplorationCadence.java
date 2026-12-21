package dev.shootermode.survival;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntUnaryOperator;

final class ExplorationCadence {
    static final int SURVEY_RADIUS = 128;
    static final int VEHICLE_MIN = 28;
    static final int VEHICLE_MAX = 118;
    static final int NPC_MIN = 32;
    static final int NPC_MAX = 96;
    static final int VEHICLE_INTERVAL = 40;
    static final int NPC_INTERVAL = 80;
    private static final int SECTOR = 8;
    private static final List<ExplorationCadence.Point> CHUNKS;

    private ExplorationCadence() {
    }

    static boolean inBand(int i, int j, int k, int l, int m, int n) {
        long o = (long)i - k;
        long p = (long)j - l;
        if (Math.abs(o) <= n && Math.abs(p) <= n) {
            long q = o * o + p * p;
            return q >= (long)m * m && q <= (long)n * n;
        } else {
            return false;
        }
    }

    static ExplorationCadence.Point sample(int i, int j, int k, int l, long m, IntUnaryOperator intUnaryOperator) {
        ExplorationCadence.Point point = CHUNKS.get(intUnaryOperator.applyAsInt(CHUNKS.size()));
        if (m % 3L != 0L && (k != 0 || l != 0)) {
            for (int n = 0; n < 3 && point.x * k + point.z * l < 2; n++) {
                point = CHUNKS.get(intUnaryOperator.applyAsInt(CHUNKS.size()));
            }
        }

        return new ExplorationCadence.Point(
            ((i >> 4) + point.x) * 16 + intUnaryOperator.applyAsInt(16), ((j >> 4) + point.z) * 16 + intUnaryOperator.applyAsInt(16)
        );
    }

    static {
        ArrayList arrayList = new ArrayList();

        for (int i = -8; i <= 8; i++) {
            for (int j = -8; j <= 8; j++) {
                if (i * i + j * j <= 64) {
                    arrayList.add(new ExplorationCadence.Point(i, j));
                }
            }
        }

        CHUNKS = List.copyOf(arrayList);
    }

    record Point(int x, int z) {
    }
}
