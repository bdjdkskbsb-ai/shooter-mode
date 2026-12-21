package dev.shootermode.client;

import java.lang.reflect.Field;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.world.inventory.Slot;

final class FieldSlotProjection {
    private static final Field X = coordinate("f_40220_", "x");
    private static final Field Y = coordinate("f_40221_", "y");
    private final Slot[] original;
    private final int[] sx;
    private final int[] sy;
    private boolean applied;

    private FieldSlotProjection(List<Slot> list) {
        this.original = list.toArray(Slot[]::new);
        this.sx = new int[this.original.length];
        this.sy = new int[this.original.length];

        for (int i = 0; i < this.original.length; i++) {
            this.sx[i] = this.original[i].f_40220_;
            this.sy[i] = this.original[i].f_40221_;
        }
    }

    private static Field coordinate(String... strings) {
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

    static FieldSlotProjection attach(List<Slot> list) {
        if (X != null && Y != null && list.size() == 46) {
            for (int i = 0; i < list.size(); i++) {
                Slot slot = (Slot)list.get(i);
                if (slot == null || !FieldInventoryLayout.original(i, slot.f_40220_, slot.f_40221_)) {
                    return null;
                }
            }

            return new FieldSlotProjection(list);
        } else {
            return null;
        }
    }

    boolean matches(List<Slot> list) {
        if (list.size() != this.original.length) {
            return false;
        } else {
            for (int i = 0; i < this.original.length; i++) {
                Slot slot = (Slot)list.get(i);
                if (slot != this.original[i] || slot.f_40220_ != this.sx[i] || slot.f_40221_ != this.sy[i]) {
                    return false;
                }
            }

            return true;
        }
    }

    <T> T with(List<Slot> list, FieldInventoryLayout fieldInventoryLayout, Supplier<T> supplier, Supplier<T> supplier1) {
        if (this.applied) {
            return (T)supplier.get();
        } else if (!this.matches(list)) {
            return (T)supplier1.get();
        } else {
            int i = 0;

            try {
                try {
                    for (int j = 0; j < this.original.length; j++) {
                        i = j + 1;
                        X.setInt(this.original[j], fieldInventoryLayout.sx[j]);
                        Y.setInt(this.original[j], fieldInventoryLayout.sy[j]);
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
                if (X.getInt(this.original[j]) != this.sx[j]) {
                    X.setInt(this.original[j], this.sx[j]);
                }

                if (Y.getInt(this.original[j]) != this.sy[j]) {
                    Y.setInt(this.original[j], this.sy[j]);
                }
            } catch (IllegalAccessException illegalAccessException) {
                throw new IllegalStateException("Could not restore vanilla inventory coordinates", illegalAccessException);
            }
        }
    }
}
