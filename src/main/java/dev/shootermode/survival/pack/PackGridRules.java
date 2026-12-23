package dev.shootermode.survival.pack;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

final class PackGridRules {
    static final int COLUMNS = 9;

    private PackGridRules() {
    }

    static boolean valid(int i, List<PackGridRules.Entry> list) {
        if ((i == 3 || i == 4) && list != null && list.size() <= 9 * i) {
            long l = 0L;
            HashSet hashSet = new HashSet();

            for (PackGridRules.Entry entry : list) {
                if (entry != null && entry.id != null && entry.size != null && hashSet.add(entry.id)) {
                    long m = mask(i, entry.column, entry.row, entry.footprint());
                    if (m != 0L && (l & m) == 0L) {
                        l |= m;
                        continue;
                    }

                    return false;
                }

                return false;
            }

            return true;
        } else {
            return false;
        }
    }

    static Optional<List<PackGridRules.Entry>> move(int i, List<PackGridRules.Entry> list, UUID uUID, int j, int k, boolean bl) {
        if (valid(i, list) && uUID != null) {
            ArrayList arrayList = new ArrayList(list);

            for (int l = 0; l < arrayList.size(); l++) {
                PackGridRules.Entry entry = (PackGridRules.Entry)arrayList.get(l);
                if (entry.id.equals(uUID)) {
                    arrayList.set(l, new PackGridRules.Entry(uUID, j, k, entry.size, bl));
                    return valid(i, arrayList) ? Optional.of(List.copyOf(arrayList)) : Optional.empty();
                }
            }

            return Optional.empty();
        } else {
            return Optional.empty();
        }
    }

    static Optional<PackGridRules.Entry> find(int i, List<PackGridRules.Entry> list, UUID uUID, PackGridRules.Size size, boolean bl) {
        if (valid(i, list) && uUID != null && size != null && !list.stream().anyMatch(entry1 -> entry1.id.equals(uUID))) {
            long l = 0L;

            for (PackGridRules.Entry entry : list) {
                l |= mask(i, entry.column, entry.row, entry.footprint());
            }

            PackGridRules.Size size1 = bl ? size.rotated() : size;

            for (int k = 0; k < i; k++) {
                for (int j = 0; j < 9; j++) {
                    long m = mask(i, j, k, size1);
                    if (m != 0L && (l & m) == 0L) {
                        return Optional.of(new PackGridRules.Entry(uUID, j, k, size, bl));
                    }
                }
            }

            return Optional.empty();
        } else {
            return Optional.empty();
        }
    }

    private static long mask(int i, int j, int k, PackGridRules.Size size) {
        if (j >= 0 && k >= 0 && j <= 9 - size.width && k <= i - size.height) {
            long l = 0L;
            int m = (1 << size.width) - 1;

            for (int n = 0; n < size.height; n++) {
                l |= (long)m << (k + n) * 9 + j;
            }

            return l;
        } else {
            return 0L;
        }
    }

    record Entry(UUID id, int column, int row, PackGridRules.Size size, boolean rotated) {
        PackGridRules.Size footprint() {
            return this.rotated ? this.size.rotated() : this.size;
        }
    }

    record Size(int width, int height) {
        Size(int width, int height) {
            if (width >= 1 && width <= 5 && height >= 1 && height <= 5) {
                this.width = width;
                this.height = height;
            } else {
                throw new IllegalArgumentException("Invalid grid item size");
            }
        }

        PackGridRules.Size rotated() {
            return new PackGridRules.Size(this.height, this.width);
        }
    }
}
