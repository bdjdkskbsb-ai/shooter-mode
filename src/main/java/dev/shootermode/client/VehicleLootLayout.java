package dev.shootermode.client;

final class VehicleLootLayout {
    static final int GAP = 6;
    final int width;
    final int height;
    final VehicleLootLayout.Box player;
    final VehicleLootLayout.Box cargo;
    final VehicleLootLayout.Box gear;
    final VehicleLootLayout.Box pockets;
    final VehicleLootLayout.Box rig;
    final VehicleLootLayout.Box stow;
    final VehicleLootLayout.Box quick;
    final int moduleY;
    final int cell;
    final int groupInset;
    final int[] x;
    final int[] y;

    private static int ceil(int i, int j) {
        return (i + j - 1) / j;
    }

    private VehicleLootLayout(int i, int j, int k, boolean bl, int l, int m, boolean bl1) {
        this.cell = l;
        int n = i * l + 14;
        int o = j * l + 14;
        int p = ceil(k, j);
        this.width = n + o + 6 + 12;
        byte b = 6;
        int q = b + 4;
        boolean bl2 = l == 17;
        int r = n - 8;
        int s = bl2 ? 21 : 24;
        int t = bl2 ? 26 : 27;
        int u = bl2 ? 10 : 13;
        int v = bl2 ? 1 : 2;
        this.groupInset = bl2 ? 9 : 11;
        this.gear = new VehicleLootLayout.Box(q, s, r, t);
        int w = this.gear.y() + this.gear.h() + v;
        if (bl1) {
            int xx = l * 4 + 2;
            int yx = i - 4;
            this.pockets = new VehicleLootLayout.Box(q, w, xx, l + u);
            this.rig = new VehicleLootLayout.Box(q + xx + 1, w, r - xx - 1, ceil(8, yx) * l + u);
        } else {
            this.pockets = new VehicleLootLayout.Box(q, w, r, ceil(4, i) * l + u);
            this.rig = new VehicleLootLayout.Box(q, this.pockets.y() + this.pockets.h() + v, r, ceil(8, i) * l + u);
        }

        this.stow = new VehicleLootLayout.Box(q, Math.max(this.pockets.y() + this.pockets.h(), this.rig.y() + this.rig.h()) + v, r, ceil(15, i) * l + u);
        this.quick = new VehicleLootLayout.Box(q, this.stow.y() + this.stow.h() + v, r, ceil(9, i) * l + u);
        int bb = bl2 ? 20 : 23;
        int bc = m + p * l + (bl ? 40 : 8);
        this.height = Math.max(this.quick.y() + this.quick.h() + (bl2 ? 7 : 9), bc);
        this.player = new VehicleLootLayout.Box(b, bb, n, this.height - bb - 6);
        this.cargo = new VehicleLootLayout.Box(b + n + 6, bb, o, this.height - bb - 6);
        this.moduleY = m + p * l + 4;
        int z = bl ? 3 : 0;
        this.x = new int[k + z + 36];
        this.y = new int[this.x.length];

        for (int ba = 0; ba < k; ba++) {
            this.x[ba] = this.cargo.x() + 7 + ba % j * l;
            this.y[ba] = m + ba / j * l;
        }

        for (int bd = 0; bd < z; bd++) {
            this.x[k + bd] = this.cargo.x() + 7 + bd * l;
            this.y[k + bd] = this.moduleY + 12;
        }

        int be = k + z;
        this.group(this.pockets, be, 4, bl1 ? 4 : i);
        this.group(this.rig, be + 4, 8, bl1 ? i - 4 : i);
        this.group(this.stow, be + 12, 15, i);
        this.group(this.quick, be + 27, 9, i);
    }

    private void group(VehicleLootLayout.Box box, int i, int j, int k) {
        for (int l = 0; l < j; l++) {
            this.x[i + l] = box.x() + 2 + l % k * this.cell;
            this.y[i + l] = box.y() + this.groupInset + l / k * this.cell;
        }
    }

    static VehicleLootLayout find(int i, int j, int k, int l, boolean bl) {
        for (boolean bl1 : new boolean[]{false, true}) {
            int m = bl1 ? 17 : 18;
            int n = bl1 ? 37 : 42;

            for (int o : new int[]{9, 8, 7, 6, 5}) {
                for (int p = l; p >= 4; p--) {
                    if ((o + p) * m + 56 <= i) {
                        VehicleLootLayout vehicleLootLayout = new VehicleLootLayout(o, p, k * l, bl, m, n, o >= 7);
                        if (vehicleLootLayout.height + 6 <= j) {
                            return vehicleLootLayout;
                        }
                    }
                }
            }
        }

        return null;
    }

    record Box(int x, int y, int w, int h) {
    }
}
