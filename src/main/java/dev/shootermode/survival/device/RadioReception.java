package dev.shootermode.survival.device;

import java.util.UUID;

final class RadioReception {
    private RadioReception() {
    }

    static RadioReception.Grade grade(int i) {
        if (i == 0) {
            return RadioReception.Grade.EXCELLENT;
        } else if (i > 0 && i <= 2) {
            return RadioReception.Grade.GOOD;
        } else {
            return i > 2 && i <= 5 ? RadioReception.Grade.WEAK : RadioReception.Grade.NONE;
        }
    }

    static int radius(RadioReception.Grade grade, UUID uUID) {
        return switch (grade) {
            case GOOD -> 45;
            case EXCELLENT -> Math.floorMod(uUID.getLeastSignificantBits() ^ uUID.getMostSignificantBits(), 12) == 0 ? 0 : 20;
            default -> throw new IllegalArgumentException("Only a clear transmission yields a map lead");
        };
    }

    static <T> RadioReception.Reading<T> atDial(int i, int j, Iterable<RadioReception.Carrier<T>> iterable, int k) {
        RadioReception.Reading reading = new RadioReception.Reading(null, RadioReception.Grade.NONE, 0);
        if (i >= 1 && i <= 4 && j >= 400 && j <= 499) {
            for (RadioReception.Carrier carrier : iterable) {
                if (carrier.station() != null && carrier.channel() == i && carrier.frequency() >= 400 && carrier.frequency() <= 499) {
                    int l = Math.abs(carrier.frequency() - j);
                    RadioReception.Grade grade = grade(l);
                    if (grade != RadioReception.Grade.NONE) {
                        int m = RadioTuning.rangedStrength(l, 2, carrier.distanceSquared(), k);
                        if (m > 0 && (grade.ordinal() > reading.grade().ordinal() || grade == reading.grade() && m > reading.strength())) {
                            reading = new RadioReception.Reading<>(carrier.station(), grade, m);
                        }
                    }
                }
            }

            return reading;
        } else {
            return reading;
        }
    }

    static String signalStatus(RadioReception.Grade grade) {
        return switch (grade) {
            case GOOD -> "radio_good";
            case EXCELLENT -> "radio_excellent";
            case WEAK -> "radio_weak";
            case NONE -> "radio_no_signal";
        };
    }

    static String cacheHint(double d) {
        if (d <= 16.0) {
            return "Осмотри ближайшее здание.";
        } else if (d <= 1024.0) {
            return "Осмотри здания в ближайших кварталах.";
        } else {
            return d <= 4096.0 ? "Ищи в нескольких десятках блоков от места приёма." : "Тайник не у самой точки приёма. Ищи дальше по этому направлению.";
        }
    }

    record Carrier<T>(T station, int channel, int frequency, double distanceSquared) {
    }

    static enum Grade {
        NONE,
        WEAK,
        GOOD,
        EXCELLENT;

        boolean recordable() {
            return this == GOOD || this == EXCELLENT;
        }
    }

    record Reading<T>(T station, RadioReception.Grade grade, int strength) {
    }
}
