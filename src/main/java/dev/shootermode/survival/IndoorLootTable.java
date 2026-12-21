package dev.shootermode.survival;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntUnaryOperator;

final class IndoorLootTable {
    private static final int[] WEIGHTS = new int[]{5, 36, 26, 17, 16};

    private IndoorLootTable() {
    }

    static IndoorLootTable.Tier tier(IndoorLootTable.Variant variant, int i) {
        if (i >= 0 && i < 100) {
            return switch (variant) {
                case INDOOR -> cutoffs(i, 15, 67, 92);
                case OUTDOOR -> cutoffs(i, 8, 73, 95);
                case SATELLITE -> cutoffs(i, 0, 85, 100);
            };
        } else {
            throw new IllegalArgumentException("Expected 0..99");
        }
    }

    private static IndoorLootTable.Tier cutoffs(int i, int j, int k, int l) {
        if (i < j) {
            return IndoorLootTable.Tier.EMPTY;
        } else if (i < k) {
            return IndoorLootTable.Tier.COMMON;
        } else {
            return i < l ? IndoorLootTable.Tier.UNCOMMON : IndoorLootTable.Tier.RARE;
        }
    }

    static IndoorLootTable.Plan roll(IndoorLootTable.Variant variant, IntUnaryOperator intUnaryOperator) {
        IndoorLootTable.Tier tier = tier(variant, intUnaryOperator.applyAsInt(100));
        if (tier == IndoorLootTable.Tier.EMPTY) {
            return new IndoorLootTable.Plan(tier, 0, List.of());
        } else {
            int i = switch (tier) {
                case COMMON -> intUnaryOperator.applyAsInt(4) == 0 ? 2 : 1;
                case UNCOMMON -> 2 + intUnaryOperator.applyAsInt(2);
                case RARE -> 3 + intUnaryOperator.applyAsInt(2);
                default -> throw new IllegalStateException();
            };
            ArrayList arrayList = new ArrayList(WEIGHTS.length);
            int[] j = (int[])WEIGHTS.clone();
            int k = 100;

            while (k > 0) {
                int l = intUnaryOperator.applyAsInt(k);

                for (IndoorLootTable.Kind kind : IndoorLootTable.Kind.values()) {
                    int m = kind.ordinal();
                    int n = j[m];
                    if (l < n) {
                        arrayList.add(kind);
                        j[m] = 0;
                        k -= n;
                        break;
                    }

                    l -= n;
                }
            }

            return new IndoorLootTable.Plan(tier, i, List.copyOf(arrayList));
        }
    }

    static int units(IndoorLootTable.Kind kind, IndoorLootTable.Tier tier, boolean bl, IntUnaryOperator intUnaryOperator) {
        if (tier == IndoorLootTable.Tier.EMPTY) {
            return 0;
        } else {
            return switch (kind) {
                case PDA -> 1;
                case FOOD -> {
                    switch (tier) {
                        case COMMON:
                            yield 1 + intUnaryOperator.applyAsInt(3);
                        case UNCOMMON:
                            yield 3 + intUnaryOperator.applyAsInt(3);
                        case RARE:
                            yield 5 + intUnaryOperator.applyAsInt(4);
                        default:
                            throw new IllegalStateException();
                    }
                }
                case AMMUNITION -> {
                    switch (tier) {
                        case COMMON:
                            yield bl ? 2 + intUnaryOperator.applyAsInt(3) : 4 + intUnaryOperator.applyAsInt(5);
                        case UNCOMMON:
                            yield bl ? 4 + intUnaryOperator.applyAsInt(3) : 8 + intUnaryOperator.applyAsInt(7);
                        case RARE:
                            yield bl ? 6 + intUnaryOperator.applyAsInt(5) : 14 + intUnaryOperator.applyAsInt(9);
                        default:
                            throw new IllegalStateException();
                    }
                }
                case BATTERY, FUEL -> tier == IndoorLootTable.Tier.RARE ? 1 + intUnaryOperator.applyAsInt(2) : 1;
            };
        }
    }

    static enum Kind {
        PDA,
        FOOD,
        AMMUNITION,
        BATTERY,
        FUEL;
    }

    record Plan(IndoorLootTable.Tier tier, int categories, List<IndoorLootTable.Kind> choices) {
    }

    static enum Tier {
        EMPTY,
        COMMON,
        UNCOMMON,
        RARE;
    }

    static enum Variant {
        INDOOR,
        OUTDOOR,
        SATELLITE;
    }
}
