package dev.shootermode.survival;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntUnaryOperator;

final class ResidentialLoot {
    private ResidentialLoot() {
    }

    static ResidentialLoot.Plan roll(boolean bl, boolean bl1, IntUnaryOperator intUnaryOperator) {
        if (!bl1 && intUnaryOperator.applyAsInt(100) < (bl ? 9 : 12)) {
            return new ResidentialLoot.Plan(false, List.of());
        } else {
            boolean bl2 = intUnaryOperator.applyAsInt(100) < 14;
            int i = intUnaryOperator.applyAsInt(100);
            ResidentialLoot.Kind kind = i < 57 ? ResidentialLoot.Kind.FOOD : (i < 87 ? ResidentialLoot.Kind.BATTERY : ResidentialLoot.Kind.TABLET);
            ArrayList arrayList = new ArrayList(4);
            arrayList.add(kind);
            if (intUnaryOperator.applyAsInt(100) < (bl2 ? 75 : 40)) {
                int j = intUnaryOperator.applyAsInt(100);
                if (kind == ResidentialLoot.Kind.FOOD) {
                    arrayList.add(j < 68 ? ResidentialLoot.Kind.BATTERY : ResidentialLoot.Kind.TABLET);
                } else if (kind == ResidentialLoot.Kind.BATTERY) {
                    arrayList.add(j < 81 ? ResidentialLoot.Kind.FOOD : ResidentialLoot.Kind.TABLET);
                } else {
                    arrayList.add(j < 66 ? ResidentialLoot.Kind.FOOD : ResidentialLoot.Kind.BATTERY);
                }
            }

            int l = intUnaryOperator.applyAsInt(100);
            if (l < 4) {
                arrayList.add(ResidentialLoot.Kind.RADIO);
            } else if (l < 7) {
                arrayList.add(ResidentialLoot.Kind.SMALL_ACCUMULATOR);
            }

            int k = intUnaryOperator.applyAsInt(1000);
            if (k < 3) {
                arrayList.add(ResidentialLoot.Kind.PISTOL_PAIR);
            } else if (k < 7) {
                arrayList.add(ResidentialLoot.Kind.AUTOMATIC_AMMO);
            } else if (k < 10) {
                arrayList.add(ResidentialLoot.Kind.BOLT_AMMO);
            }

            // Independent, ordinary cash bonus; the previous category rolls stay unchanged.
            if (intUnaryOperator.applyAsInt(100) < (bl2 ? 42 : 18)) arrayList.add(ResidentialLoot.Kind.CASH);
            return new ResidentialLoot.Plan(bl2, List.copyOf(arrayList));
        }
    }

    static int units(ResidentialLoot.Kind kind, boolean bl, IntUnaryOperator intUnaryOperator) {
        return switch (kind) {
            case CASH -> bl ? 20 + intUnaryOperator.applyAsInt(21) : 1 + intUnaryOperator.applyAsInt(16);
            case FOOD -> bl ? 3 + intUnaryOperator.applyAsInt(5) : 1 + intUnaryOperator.applyAsInt(3);
            case BATTERY -> bl ? 2 + intUnaryOperator.applyAsInt(3) : 1 + intUnaryOperator.applyAsInt(2);
            case PISTOL_PAIR -> bl ? 10 + intUnaryOperator.applyAsInt(7) : 5 + intUnaryOperator.applyAsInt(5);
            case AUTOMATIC_AMMO -> bl ? 13 + intUnaryOperator.applyAsInt(8) : 5 + intUnaryOperator.applyAsInt(8);
            case BOLT_AMMO -> bl ? 8 + intUnaryOperator.applyAsInt(3) : 5 + intUnaryOperator.applyAsInt(3);
            default -> 1;
        };
    }

    static enum Kind {
        FOOD,
        BATTERY,
        TABLET,
        RADIO,
        SMALL_ACCUMULATOR,
        PISTOL_PAIR,
        AUTOMATIC_AMMO,
        BOLT_AMMO,
        CASH;
    }

    record Plan(boolean rich, List<ResidentialLoot.Kind> choices) {
    }
}
