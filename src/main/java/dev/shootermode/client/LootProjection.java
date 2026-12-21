package dev.shootermode.client;

import java.lang.reflect.Field;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

final class LootProjection {
    private static final Field X = field("f_40220_", "x");
    private static final Field Y = field("f_40221_", "y");
    private final Slot[] slots;
    private final int[] xs;
    private final int[] ys;
    private boolean applied;

    private LootProjection(List<Slot> list) {
        this.slots = list.toArray(Slot[]::new);
        this.xs = new int[this.slots.length];
        this.ys = new int[this.slots.length];

        for (int i = 0; i < this.slots.length; i++) {
            this.xs[i] = this.slots[i].f_40220_;
            this.ys[i] = this.slots[i].f_40221_;
        }
    }

    private static Field field(String... strings) {
        for (String string : strings) {
            try {
                Field field = Slot.class.getField(string);
                if (field.getType() == int.class && field.trySetAccessible()) {
                    return field;
                }
            } catch (RuntimeException | ReflectiveOperationException reflectiveOperationException) {
            }
        }

        return null;
    }

    static LootProjection attach(List<Slot> list, Inventory inventory, int i, int j) {
        if (X != null && Y != null && LootLayout.countMatches(j, i) && list.size() == i + 36) {
            Slot slot = (Slot)list.get(0);
            if (slot != null && slot.f_40218_ != null && slot.f_40218_ != inventory) {
                int k = 0;

                while (k < list.size()) {
                    Slot slot1 = (Slot)list.get(k);
                    if (slot1 != null && slot1.f_40219_ == k) {
                        int l = k - i;
                        int m = k < i ? k : (l < 27 ? l + 9 : l - 27);
                        int n = k < i ? k % 9 : l % 9;
                        int o = 8 + n * 18;

                        int p = switch (j) {
                            case 1, 3 -> 84;
                            case 2 -> 51;
                            default -> 103 + (i / 9 - 4) * 18;
                        };
                        int q = k < i ? 18 + k / 9 * 18 : (l < 27 ? p + l / 9 * 18 : p + 58);
                        if (k < i && j == 2) {
                            o = 44 + k * 18;
                            q = 20;
                        }

                        if (k < i && j == 3) {
                            o = 62 + k % 3 * 18;
                            q = 17 + k / 3 * 18;
                        }

                        if (slot1.f_40218_ == (k < i ? slot.f_40218_ : inventory) && slot1.m_150661_() == m && slot1.f_40220_ == o && slot1.f_40221_ == q) {
                            k++;
                            continue;
                        }

                        return null;
                    }

                    return null;
                }

                return new LootProjection(list);
            } else {
                return null;
            }
        } else {
            return null;
        }
    }

    private boolean matches(List<Slot> list) {
        if (list.size() != this.slots.length) {
            return false;
        } else {
            for (int i = 0; i < this.slots.length; i++) {
                if (list.get(i) != this.slots[i] || this.slots[i].f_40220_ != this.xs[i] || this.slots[i].f_40221_ != this.ys[i] || this.slots[i].f_40219_ != i
                    )
                 {
                    return false;
                }
            }

            return true;
        }
    }

    <T> T with(List<Slot> list, LootLayout lootLayout, Supplier<T> supplier, Supplier<T> supplier1) {
        if (this.applied) {
            return (T)supplier.get();
        } else if (!this.matches(list)) {
            return (T)supplier1.get();
        } else {
            int i = 0;

            try {
                try {
                    for (int j = 0; j < this.slots.length; j++) {
                        i = j + 1;
                        X.setInt(this.slots[j], lootLayout.sx[j]);
                        Y.setInt(this.slots[j], lootLayout.sy[j]);
                    }
                } catch (RuntimeException | ReflectiveOperationException reflectiveOperationException) {
                    this.restore(i);
                    i = 0;
                    return (T)supplier1.get();
                }

                this.applied = true;
                return (T)supplier.get();
            } finally {
                this.applied = false;
                this.restore(i);
            }
        }
    }

    private void restore(int i) {
        for (int j = 0; j < i; j++) {
            try {
                if (X.getInt(this.slots[j]) != this.xs[j]) {
                    X.setInt(this.slots[j], this.xs[j]);
                }

                if (Y.getInt(this.slots[j]) != this.ys[j]) {
                    Y.setInt(this.slots[j], this.ys[j]);
                }
            } catch (IllegalAccessException illegalAccessException) {
                throw new IllegalStateException("Could not restore vanilla loot coordinates", illegalAccessException);
            }
        }
    }
}
