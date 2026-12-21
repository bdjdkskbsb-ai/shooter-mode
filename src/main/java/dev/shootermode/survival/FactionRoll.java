package dev.shootermode.survival;

import java.util.List;

final class FactionRoll {
    private FactionRoll() {
    }

    static FactionRoll.Kind pick(int i, boolean bl) {
        if (i < 0 || i >= 100) {
            throw new IllegalArgumentException("Expected 0..99");
        } else if (i < 42) {
            return FactionRoll.Kind.SURVIVOR;
        } else if (i < 62) {
            return FactionRoll.Kind.MILITARY;
        } else if (i < 86) {
            return bl ? FactionRoll.Kind.SURVIVOR : FactionRoll.Kind.MARAUDER;
        } else {
            return FactionRoll.Kind.MERCENARY;
        }
    }

    static List<FactionRoll.Kind> companions(FactionRoll.Kind kind, boolean bl, int i, int j, int k) {
        if (i >= 25 && (!bl || kind != FactionRoll.Kind.MARAUDER)) {
            FactionRoll.Kind kind1 = kind == FactionRoll.Kind.MERCENARY
                ? (j < 40 ? FactionRoll.Kind.SURVIVOR : (j >= 72 && !bl ? FactionRoll.Kind.MARAUDER : FactionRoll.Kind.MILITARY))
                : kind;
            FactionRoll.Kind kind2 = kind == FactionRoll.Kind.MERCENARY ? kind1 : alternate(kind1, k);
            return i < 85 ? List.of(kind2) : List.of(kind2, kind1);
        } else {
            return List.of();
        }
    }

    private static FactionRoll.Kind alternate(FactionRoll.Kind kind, int i) {
        if (i >= 78) {
            return FactionRoll.Kind.MERCENARY;
        } else {
            return switch (kind) {
                case SURVIVOR -> i >= 52 ? FactionRoll.Kind.MILITARY : kind;
                case MILITARY -> i >= 52 ? FactionRoll.Kind.SURVIVOR : kind;
                default -> kind;
            };
        }
    }

    static enum Kind {
        SURVIVOR,
        MILITARY,
        MARAUDER,
        MERCENARY;
    }
}
