package dev.shootermode.survival.device;

import java.util.Collection;

final class RadioStationPlan {
    static final int TOLERANCE = 2;
    private static final int LOW = 410;
    private static final int WIDTH = 80;
    private static final int CHANNELS = 4;

    private RadioStationPlan() {
    }

    static RadioStationPlan.Dial allocate(int i, int j, int k, Collection<RadioStationPlan.Dial> collection) {
        long l = mix(-7046029254386353131L ^ i);
        l = mix(l ^ j);
        l = mix(l ^ k);
        int m = Math.floorMod(l, 320);
        int[][] n = new int[4][80];

        for (RadioStationPlan.Dial dial : collection) {
            if (dial.channel() >= 1 && dial.channel() <= 4) {
                int o = Math.max(410, dial.frequency() - 4);
                int p = Math.min(489, dial.frequency() + 4);

                for (int q = o; q <= p; q++) {
                    n[dial.channel() - 1][q - 410]++;
                }
            }
        }

        int t = Integer.MAX_VALUE;
        RadioStationPlan.Dial dial1 = null;

        for (int u = 0; u < 320; u++) {
            int v = (m + u * 37) % 320;
            int w = v / 80;
            int r = v % 80;
            int s = n[w][r];
            if (s < t) {
                t = s;
                dial1 = new RadioStationPlan.Dial(w + 1, 410 + r);
                if (s == 0) {
                    break;
                }
            }
        }

        return dial1;
    }

    static RadioStationPlan.Dial allocateSatellite(
        int i, int j, int k, Collection<RadioStationPlan.Dial> collection, Collection<RadioStationPlan.Dial> collection1
    ) {
        if (collection1.isEmpty()) {
            return null;
        } else {
            long l = mix(mix(mix(-7046029254386353131L ^ i) ^ j) ^ k);
            int m = Math.floorMod(l, 320);

            for (int n = 0; n < 320; n++) {
                int o = (m + n * 37) % 320;
                RadioStationPlan.Dial dial = new RadioStationPlan.Dial(o / 80 + 1, 410 + o % 80);
                if (!collection1.stream().anyMatch(dial2 -> Math.abs(dial2.frequency() - dial.frequency()) <= 10)
                    && !collection.stream().anyMatch(dial2 -> dial2.channel() == dial.channel() && Math.abs(dial2.frequency() - dial.frequency()) <= 4)) {
                    return dial;
                }
            }

            return null;
        }
    }

    private static long mix(long l) {
        l = (l ^ l >>> 30) * -4658895280553007687L;
        l = (l ^ l >>> 27) * -7723592293110705685L;
        return l ^ l >>> 31;
    }

    record Dial(int channel, int frequency) {
    }
}
