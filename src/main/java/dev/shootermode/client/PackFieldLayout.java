package dev.shootermode.client;

final class PackFieldLayout {
    final int rows;
    final int width;
    final int height;
    final int bx;
    final int by;
    final int step;
    final PackFieldLayout.Box gear;
    final PackFieldLayout.Box pockets;
    final PackFieldLayout.Box rig;
    final PackFieldLayout.Box cargo;
    final PackFieldLayout.Box quick;
    final PackFieldLayout.Box bag;
    final boolean wide;
    final int[] ix = new int[36];
    final int[] iy = new int[36];

    private PackFieldLayout(int i, int j, int k, boolean bl) {
        this.rows = i;
        this.step = k;
        this.wide = bl;
        if (bl) {
            byte e = 8;
            int m = k * j + 7;
            byte b = 2;
            byte c = 11;
            byte d = 2;
            int n = j - 4;
            this.gear = new PackFieldLayout.Box(e, 24, m, 26);
            this.pockets = new PackFieldLayout.Box(e, 52, 4 * k + 3, k + c);
            this.rig = new PackFieldLayout.Box(e + this.pockets.w() + 1, 52, m - this.pockets.w() - 1, ceil(8, n) * k + c);
            this.cargo = new PackFieldLayout.Box(e, this.rig.y() + this.rig.h() + d, m, ceil(15, j) * k + c);
            this.quick = new PackFieldLayout.Box(e, this.cargo.y() + this.cargo.h() + d, m, ceil(9, j) * k + c);
            this.bag = new PackFieldLayout.Box(e + m + 8, 24, 176, i * 18 + 23);
            this.width = this.bag.x() + this.bag.w() + 8;
            this.height = Math.max(this.quick.y() + this.quick.h(), this.bag.y() + this.bag.h()) + 22;
            this.bx = this.bag.x() + 7;
            this.by = this.bag.y() + 16;
            this.assign(this.pockets, 9, 4, 4, b);
            this.assign(this.rig, 13, 8, n, b);
            this.assign(this.cargo, 21, 15, j, b);
            this.assign(this.quick, 0, 9, j, b);
        } else {
            this.width = 180;
            this.height = 137 + i * 18;
            this.bx = 9;
            this.by = 31;
            this.gear = this.pockets = this.rig = this.cargo = this.quick = this.bag = null;

            for (int l = 0; l < 36; l++) {
                this.ix[l] = 9 + 18 * (l % 9);
                this.iy[l] = 52 + i * 18 + 18 * (l / 9);
            }
        }
    }

    private static int ceil(int i, int j) {
        return (i + j - 1) / j;
    }

    private void assign(PackFieldLayout.Box box, int i, int j, int k, int l) {
        for (int m = 0; m < j; m++) {
            this.ix[i + m] = box.x() + l + m % k * this.step;
            this.iy[i + m] = box.y() + 9 + m / k * this.step;
        }
    }

    static PackFieldLayout choose(int i, int j, int k) {
        for (int l : new int[]{18, 17}) {
            for (int m : new int[]{9, 8, 7}) {
                PackFieldLayout packFieldLayout = new PackFieldLayout(i, m, l, true);
                if (packFieldLayout.width + 4 <= j && packFieldLayout.height + 4 <= k) {
                    return packFieldLayout;
                }
            }
        }

        return new PackFieldLayout(i, 9, 18, false);
    }

    int bagAt(double d, double e) {
        d -= this.bx;
        e -= this.by;
        return Double.isFinite(d) && Double.isFinite(e) && !(d < 0.0) && !(e < 0.0) && !(d >= 162.0) && !(e >= this.rows * 18)
            ? (int)(e / 18.0) * 9 + (int)(d / 18.0)
            : -1;
    }

    int playerAt(double d, double e) {
        if (Double.isFinite(d) && Double.isFinite(e)) {
            for (int i = 0; i < 36; i++) {
                if (d >= this.ix[i] && d < this.ix[i] + this.step && e >= this.iy[i] && e < this.iy[i] + this.step) {
                    return i;
                }
            }

            return -1;
        } else {
            return -1;
        }
    }

    record Box(int x, int y, int w, int h) {
    }
}
