package dev.shootermode.survival.device;

public final class OutpostRadioDial {
    static final int CHANNEL = 5;
    static final int CENTER = 488;
    static final int RANGE = 96;

    private OutpostRadioDial() {
    }

    static OutpostRadioDial.Reading silent() {
        return new OutpostRadioDial.Reading(RadioReception.Grade.NONE, 0);
    }

    static OutpostRadioDial.Reading sample(int i, double d) {
        if (i >= 400 && i <= 499) {
            int j = Math.abs(488 - i);
            RadioReception.Grade grade = RadioReception.grade(j);
            if (grade == RadioReception.Grade.NONE) {
                return silent();
            } else {
                int k = RadioTuning.rangedStrength(j, 2, d, 96);
                return k == 0 ? silent() : new OutpostRadioDial.Reading(grade, k);
            }
        } else {
            return silent();
        }
    }

    public static int wrapDeviceChannel(int i) {
        return 1 + Math.floorMod(i - 1L, 5);
    }

    record Reading(RadioReception.Grade grade, int strength) {
    }
}
