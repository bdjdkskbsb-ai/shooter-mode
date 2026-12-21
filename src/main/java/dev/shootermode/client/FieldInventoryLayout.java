package dev.shootermode.client;

final class FieldInventoryLayout {
    static final int GRID_FIRST = 9;
    static final int GRID_LAST = 35;
    static final int GRID_STEP = 18;
    static final int SLOT_COUNT = 46;
    static final int QUICK_FIRST = 36;
    final boolean wide;
    final boolean compact;
    final int width;
    final int height;
    final int actorScale;
    final int arrowX;
    final int arrowY;
    final int[] sx = new int[46];
    final int[] sy = new int[46];
    final FieldInventoryLayout.Region gear;
    final FieldInventoryLayout.Region pockets;
    final FieldInventoryLayout.Region rig;
    final FieldInventoryLayout.Region cargo;
    final FieldInventoryLayout.Region quick;
    final FieldInventoryLayout.Region craft;
    final FieldInventoryLayout.Region backpack;
    final FieldInventoryLayout.Region preview;
    final FieldInventoryLayout.Region packSlot;
    final FieldInventoryLayout.Region packOpen;

    static boolean fits(int i, int j) {
        return i >= 192 && j >= 214;
    }

    static FieldInventoryLayout forViewport(int i, int j) {
        return !fits(i, j) ? null : new FieldInventoryLayout(i >= 356 ? 2 : (i >= 275 ? 1 : 0));
    }

    private FieldInventoryLayout(int i) {
        this.wide = i == 2;
        this.compact = i == 0;
        this.width = this.wide ? 344 : (this.compact ? 190 : 268);
        this.height = 208;
        if (this.wide) {
            this.gear = new FieldInventoryLayout.Region(6, 23, 145, 157);
            this.pockets = new FieldInventoryLayout.Region(156, 23, 101, 34);
            this.rig = new FieldInventoryLayout.Region(156, 60, 101, 48);
            this.cargo = new FieldInventoryLayout.Region(156, 111, 101, 69);
            this.backpack = new FieldInventoryLayout.Region(262, 23, 76, 45);
            this.craft = new FieldInventoryLayout.Region(262, 72, 76, 108);
            this.quick = new FieldInventoryLayout.Region(93, 183, 181, 21);
            this.preview = new FieldInventoryLayout.Region(29, 38, 95, 134);
            this.packSlot = new FieldInventoryLayout.Region(9, 124, 20, 20);
            this.packOpen = new FieldInventoryLayout.Region(267, 50, 66, 14);
            this.actorScale = 62;
            this.arrowX = 296;
            this.arrowY = 128;
            this.rows(5, 4, 11, 45, 1);
            this.slot(45, 128, 125);
            this.rows(9, 4, 162, 37, 4);
            this.rows(13, 8, 162, 72, 4);
            this.rows(21, 15, 162, 125, 5);
            this.rows(36, 9, 103, 185, 9);
            this.rows(1, 4, 281, 86, 2);
            this.slot(0, 291, 139);
        } else if (!this.compact) {
            this.gear = new FieldInventoryLayout.Region(5, 23, 114, 155);
            this.pockets = new FieldInventoryLayout.Region(123, 23, 99, 34);
            this.rig = new FieldInventoryLayout.Region(123, 60, 99, 48);
            this.cargo = new FieldInventoryLayout.Region(123, 111, 99, 67);
            this.backpack = new FieldInventoryLayout.Region(226, 23, 37, 66);
            this.craft = new FieldInventoryLayout.Region(226, 93, 37, 85);
            this.quick = new FieldInventoryLayout.Region(47, 183, 174, 21);
            this.preview = new FieldInventoryLayout.Region(27, 39, 71, 132);
            this.packSlot = new FieldInventoryLayout.Region(7, 124, 20, 20);
            this.packOpen = new FieldInventoryLayout.Region(229, 68, 31, 15);
            this.actorScale = 51;
            this.arrowX = 243;
            this.arrowY = 141;
            this.rows(5, 4, 10, 46, 1);
            this.slot(45, 100, 130);
            this.rows(9, 4, 128, 37, 4);
            this.rows(13, 8, 128, 72, 4);
            this.rows(21, 15, 128, 125, 5);
            this.rows(36, 9, 52, 185, 9);
            this.rows(1, 4, 228, 104, 2);
            this.slot(0, 237, 151);
        } else {
            this.gear = new FieldInventoryLayout.Region(5, 22, 86, 90);
            this.craft = new FieldInventoryLayout.Region(95, 22, 90, 54);
            this.backpack = new FieldInventoryLayout.Region(95, 78, 90, 37);
            this.pockets = new FieldInventoryLayout.Region(5, 115, 86, 27);
            this.rig = new FieldInventoryLayout.Region(5, 143, 86, 43);
            this.cargo = new FieldInventoryLayout.Region(94, 117, 91, 69);
            this.quick = new FieldInventoryLayout.Region(8, 187, 174, 20);
            this.preview = new FieldInventoryLayout.Region(29, 33, 55, 59);
            this.packSlot = new FieldInventoryLayout.Region(34, 92, 20, 20);
            this.packOpen = new FieldInventoryLayout.Region(100, 101, 80, 12);
            this.actorScale = 30;
            this.arrowX = 143;
            this.arrowY = 55;
            this.rows(5, 4, 10, 37, 1);
            this.slot(45, 66, 92);
            this.rows(9, 4, 10, 124, 4);
            this.rows(13, 8, 10, 152, 4);
            this.rows(21, 15, 96, 130, 5);
            this.rows(36, 9, 15, 189, 9);
            this.rows(1, 4, 101, 39, 2);
            this.slot(0, 163, 48);
        }
    }

    FieldInventoryLayout hideNativeGrid() {
        FieldInventoryLayout fieldInventoryLayout1 = new FieldInventoryLayout(this.wide ? 2 : (this.compact ? 0 : 1));

        for (int i = 9; i <= 35; i++) {
            fieldInventoryLayout1.slot(i, -4096, -4096);
        }

        return fieldInventoryLayout1;
    }

    int gridAt(double d, double e) {
        for (int i = 9; i <= 35; i++) {
            int j = i != 12 && i != 16 && i != 20 && i != 25 && i != 30 && i != 35 ? 18 : 17;
            int k = i > 12 && (i < 17 || i > 20) && i < 31 ? 18 : 17;
            if (d >= this.sx[i] - 1 && d < this.sx[i] - 1 + j && e >= this.sy[i] - 1 && e < this.sy[i] - 1 + k) {
                return i;
            }
        }

        return -1;
    }

    private void rows(int i, int j, int k, int l, int m) {
        for (int n = 0; n < j; n++) {
            this.slot(i + n, k + 18 * (n % m), l + 18 * (n / m));
        }
    }

    private void slot(int i, int j, int k) {
        this.sx[i] = j;
        this.sy[i] = k;
    }

    static boolean original(int i, int j, int k) {
        if (i < 0 || i >= 46) {
            return false;
        } else if (i == 0) {
            return j == 154 && k == 28;
        } else if (i <= 4) {
            return j == 98 + (i - 1) % 2 * 18 && k == 18 + (i - 1) / 2 * 18;
        } else if (i <= 8) {
            return j == 8 && k == 8 + (i - 5) * 18;
        } else if (i <= 35) {
            return j == 8 + (i - 9) % 9 * 18 && k == 84 + (i - 9) / 9 * 18;
        } else {
            return i <= 44 ? j == 8 + (i - 36) * 18 && k == 142 : j == 77 && k == 62;
        }
    }

    record Region(int x, int y, int w, int h) {
    }
}
